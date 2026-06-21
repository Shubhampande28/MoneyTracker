package com.moneytracker.service

import android.content.Context
import android.provider.Telephony
import android.util.Log
import com.moneytracker.data.AppDatabase

/**
 * One-shot scan of the existing SMS inbox so the user's recent bank/UPI texts are imported when
 * they first enable SMS capture. Reuses [TransactionCapture] (and its dedupe), so re-scanning is
 * safe and never double-inserts. Requires READ_SMS; on-device only.
 */
object SmsBackfill {

    private const val TAG = "MoneyTrackerSMS"
    private const val DEFAULT_WINDOW_DAYS = 90L

    /**
     * Imports financial SMS from the last [windowDays] days. Returns the number of new
     * transactions inserted (messages that were promos/OTPs/duplicates don't count).
     */
    suspend fun scan(context: Context, windowDays: Long = DEFAULT_WINDOW_DAYS): Int {
        val db = AppDatabase.get(context.applicationContext)
        val since = System.currentTimeMillis() - windowDays * 24L * 60 * 60 * 1000
        val projection = arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE)
        var inserted = 0

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                "${Telephony.Sms.DATE} >= ?",
                arrayOf(since.toString()),
                "${Telephony.Sms.DATE} DESC",
            )?.use { cursor ->
                val addressCol = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyCol = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateCol = cursor.getColumnIndex(Telephony.Sms.DATE)
                while (cursor.moveToNext()) {
                    val sender = if (addressCol >= 0) cursor.getString(addressCol).orEmpty() else "SMS"
                    val body = if (bodyCol >= 0) cursor.getString(bodyCol).orEmpty() else ""
                    val date = if (dateCol >= 0) cursor.getLong(dateCol) else System.currentTimeMillis()
                    if (body.isBlank()) continue
                    val didInsert = TransactionCapture.capture(
                        db = db,
                        source = SmsReceiver.SMS_SOURCE,
                        title = sender,
                        body = body,
                        timestamp = date,
                        dedupeKey = SmsReceiver.smsKey(sender, date, body),
                        reason = "sms-backfill",
                    )
                    if (didInsert) inserted++
                }
            }
        }.onFailure { Log.w(TAG, "SMS inbox scan failed", it) }

        Log.d(TAG, "SMS backfill imported $inserted transaction(s)")
        return inserted
    }
}
