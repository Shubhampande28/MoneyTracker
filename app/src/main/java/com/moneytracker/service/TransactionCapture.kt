package com.moneytracker.service

import android.util.Log
import com.moneytracker.data.AppDatabase
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import com.moneytracker.parser.MerchantCategorizer
import com.moneytracker.parser.ParseResult
import com.moneytracker.parser.TransactionParser

/**
 * Shared capture pipeline used by BOTH the notification listener and the SMS reader: it runs a
 * raw message (title + body) through [TransactionParser] and writes the result to the database,
 * deduping by a stable key. Keeping this in one place means notifications and SMS behave
 * identically (same OTP/promo/pending guards, same auto-categorization, same dedupe).
 */
object TransactionCapture {

    private const val TAG = "MoneyTrackerCapture"

    /** A quick "does this even mention a rupee amount" gate before keeping an unparsed message. */
    private val amountHint = Regex("""(?:₹|â‚¹|Ã¢â€šÂ¹|\brs\.?|\binr)\s?\d""", RegexOption.IGNORE_CASE)

    /**
     * Parse and store one message. [source] becomes the stored `sourceApp` (a package name for
     * notifications, "sms" for texts). [dedupeKey] is the stable id (notification key, or a
     * synthesized SMS key) used to avoid double-inserting replays. Returns true when a real
     * transaction row was inserted.
     */
    suspend fun capture(
        db: AppDatabase,
        source: String,
        title: String,
        body: String,
        timestamp: Long,
        dedupeKey: String?,
        reason: String,
    ): Boolean {
        val combined = listOf(title, body).filter { it.isNotEmpty() }.joinToString(" - ")
        return when (val result = TransactionParser.parse(source, title, body)) {
            is ParseResult.Otp -> {
                Log.d(TAG, "Ignored OTP/verification from $source ($reason)")
                false
            }

            is ParseResult.Parsed -> insertParsedIfNew(db, source, combined, timestamp, dedupeKey, result, reason)

            is ParseResult.Unparsed -> {
                if (amountHint.containsMatchIn(combined)) {
                    insertUnparsedIfNew(db, source, combined, timestamp, dedupeKey, result.reason, reason)
                } else {
                    Log.d(TAG, "Ignored non-financial message from $source ($reason)")
                }
                false
            }
        }
    }

    private suspend fun insertParsedIfNew(
        db: AppDatabase,
        source: String,
        rawText: String,
        timestamp: Long,
        dedupeKey: String?,
        result: ParseResult.Parsed,
        reason: String,
    ): Boolean {
        // Dedupe replays (notification backfill on reconnect, or re-scanned SMS) by stable key.
        if (dedupeKey != null && db.transactionDao().existsByNotificationKey(dedupeKey)) {
            Log.d(TAG, "Skipped already-captured key from $source ($reason)")
            return false
        }
        if (db.transactionDao().countDuplicate(source, rawText, timestamp) > 0) {
            Log.d(TAG, "Skipped duplicate parsed message from $source ($reason)")
            return false
        }

        val t = result.transaction
        val autoCategory = db.merchantRuleDao().categoryFor(t.counterparty)
            ?: MerchantCategorizer.categoryNameFor(t.counterparty)?.let { db.categoryDao().idByName(it) }

        db.transactionDao().insert(
            TransactionEntity(
                amount = t.amount,
                direction = t.direction,
                counterparty = t.counterparty,
                categoryId = autoCategory,
                sourceApp = source,
                accountHint = t.accountHint,
                timestamp = timestamp,
                rawNotificationText = rawText,
                notificationKey = dedupeKey,
            )
        )
        Log.d(TAG, "Parsed ${t.direction} ${t.amount} ${t.counterparty} ($source, $reason)")
        return true
    }

    private suspend fun insertUnparsedIfNew(
        db: AppDatabase,
        source: String,
        rawText: String,
        timestamp: Long,
        dedupeKey: String?,
        reasonText: String,
        reason: String,
    ) {
        if (dedupeKey != null && db.unparsedNotificationDao().existsByNotificationKey(dedupeKey)) {
            Log.d(TAG, "Skipped already-captured unparsed key from $source ($reason)")
            return
        }
        if (db.unparsedNotificationDao().countDuplicate(source, rawText, timestamp) > 0) {
            Log.d(TAG, "Skipped duplicate unparsed message from $source ($reason)")
            return
        }

        db.unparsedNotificationDao().insert(
            UnparsedNotification(
                sourceApp = source,
                rawText = rawText,
                timestamp = timestamp,
                notificationKey = dedupeKey,
            )
        )
        Log.d(TAG, "Unparsed financial ($reasonText) from $source ($reason): $rawText")
    }
}
