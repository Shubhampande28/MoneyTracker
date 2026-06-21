package com.moneytracker.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.moneytracker.BuildConfig
import com.moneytracker.data.AppDatabase
import com.moneytracker.data.DefaultData
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import com.moneytracker.parser.MerchantCategorizer
import com.moneytracker.parser.ParseResult
import com.moneytracker.parser.TransactionParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TransactionNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db by lazy { AppDatabase.get(applicationContext) }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        processNotification(sbn ?: return, reason = "posted")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected")
        runCatching { activeNotifications.orEmpty() }
            .onSuccess { active ->
                Log.d(TAG, "Scanning ${active.size} active notifications on listener connect")
                active.forEach { processNotification(it, reason = "active-scan") }
            }
            .onFailure { Log.w(TAG, "Unable to scan active notifications", it) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "Notification listener disconnected — requesting rebind")
        // The system sometimes unbinds the listener (low memory, app update, etc.). Ask it to
        // rebind so capture resumes automatically instead of silently staying dead.
        runCatching {
            requestRebind(ComponentName(applicationContext, TransactionNotificationListener::class.java))
        }.onFailure { Log.w(TAG, "requestRebind failed", it) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun processNotification(sbn: StatusBarNotification, reason: String) {
        val packageName = sbn.packageName ?: return
        if (packageName !in DefaultData.monitoredPackageNames && packageName !in debugTestPackages) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val combined = listOf(title, text).filter { it.isNotEmpty() }.joinToString(" - ")
        val postTime = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis()
        val notificationKey = sbn.key

        scope.launch {
            val enabled = db.monitoredAppDao().enabledPackageNames()
            if (packageName !in enabled && packageName !in debugTestPackages) {
                Log.d(TAG, "Skipping notification from disabled app $packageName")
                return@launch
            }

            when (val result = TransactionParser.parse(packageName, title, text)) {
                is ParseResult.Otp -> {
                    Log.d(TAG, "Ignored OTP/verification notification from $packageName")
                }

                is ParseResult.Parsed -> insertParsedIfNew(packageName, combined, postTime, notificationKey, result, reason)

                is ParseResult.Unparsed -> {
                    if (amountHint.containsMatchIn(combined)) {
                        insertUnparsedIfNew(packageName, combined, postTime, notificationKey, result.reason, reason)
                    } else {
                        Log.d(TAG, "Ignored non-financial notification from $packageName")
                    }
                }
            }
        }
    }

    private suspend fun insertParsedIfNew(
        packageName: String,
        rawText: String,
        postTime: Long,
        notificationKey: String?,
        result: ParseResult.Parsed,
        reason: String,
    ) {
        // Dedupe replays of a still-posted notification (backfill on reconnect) by its stable key.
        if (notificationKey != null && db.transactionDao().existsByNotificationKey(notificationKey)) {
            Log.d(TAG, "Skipped already-captured notification key from $packageName ($reason)")
            return
        }
        if (db.transactionDao().countDuplicate(packageName, rawText, postTime) > 0) {
            Log.d(TAG, "Skipped duplicate parsed notification from $packageName ($reason)")
            return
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
                sourceApp = packageName,
                accountHint = t.accountHint,
                timestamp = postTime,
                rawNotificationText = rawText,
                notificationKey = notificationKey,
            )
        )
        Log.d(TAG, "Parsed ${t.direction} ${t.amount} ${t.counterparty} ($packageName, $reason)")
    }

    private suspend fun insertUnparsedIfNew(
        packageName: String,
        rawText: String,
        postTime: Long,
        notificationKey: String?,
        reasonText: String,
        reason: String,
    ) {
        if (notificationKey != null && db.unparsedNotificationDao().existsByNotificationKey(notificationKey)) {
            Log.d(TAG, "Skipped already-captured unparsed key from $packageName ($reason)")
            return
        }
        if (db.unparsedNotificationDao().countDuplicate(packageName, rawText, postTime) > 0) {
            Log.d(TAG, "Skipped duplicate unparsed notification from $packageName ($reason)")
            return
        }

        db.unparsedNotificationDao().insert(
            UnparsedNotification(
                sourceApp = packageName,
                rawText = rawText,
                timestamp = postTime,
                notificationKey = notificationKey,
            )
        )
        Log.d(TAG, "Unparsed financial ($reasonText) from $packageName ($reason): $rawText")
    }

    companion object {
        private const val TAG = "MoneyTrackerNLS"

        private val amountHint = Regex("""(?:₹|â‚¹|Ã¢â€šÂ¹|\brs\.?|\binr)\s?\d""", RegexOption.IGNORE_CASE)

        private val debugTestPackages: Set<String> =
            if (BuildConfig.DEBUG) setOf("com.android.shell") else emptySet()
    }
}
