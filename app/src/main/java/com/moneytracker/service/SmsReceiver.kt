package com.moneytracker.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.moneytracker.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Captures incoming bank/UPI SMS as they arrive. Manifest-registered for SMS_RECEIVED, so it works
 * even when the app isn't open. Each message is fed through the shared [TransactionCapture]
 * pipeline (same parser, OTP/promo guards, dedupe) as notifications. Fully on-device.
 */
class SmsReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }.getOrNull() ?: return
        if (messages.isEmpty()) return

        // A long SMS arrives as multiple parts; stitch them back together per sender.
        val bySender = messages.groupBy { it.originatingAddress ?: it.displayOriginatingAddress ?: "SMS" }
        val pending = goAsync()
        scope.launch {
            try {
                val db = AppDatabase.get(context.applicationContext)
                bySender.forEach { (sender, parts) ->
                    val body = parts.joinToString("") { it.messageBody.orEmpty() }
                    if (body.isBlank()) return@forEach
                    val timestamp = parts.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
                    TransactionCapture.capture(
                        db = db,
                        source = SMS_SOURCE,
                        title = sender,
                        body = body,
                        timestamp = timestamp,
                        dedupeKey = smsKey(sender, timestamp, body),
                        reason = "sms-received",
                    )
                }
            } catch (t: Throwable) {
                Log.w(TAG, "SMS capture failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "MoneyTrackerSMS"
        const val SMS_SOURCE = "sms"

        /** Stable per-message key so the same SMS isn't captured twice (live + inbox backfill). */
        fun smsKey(sender: String, timestamp: Long, body: String): String =
            "sms:$sender:$timestamp:${body.hashCode()}"
    }
}
