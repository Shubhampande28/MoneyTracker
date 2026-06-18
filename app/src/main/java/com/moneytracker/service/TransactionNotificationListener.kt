package com.moneytracker.service

import android.app.Notification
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

/**
 * Listens to status-bar notifications. The system binds to this only after the user grants
 * "Notification access" in Settings (see Onboarding / Settings screens).
 *
 * PHASE 1 (current): for every notification from an *enabled* monitored app, extract
 * title + text and store it verbatim in the unparsed_notifications table. This lets us verify
 * end-to-end capture on a real device (GPay/PhonePe don't exist on emulators) before any
 * parsing logic is written.
 *
 * PHASE 2 will insert a TransactionParser call at the marked spot below: OTP notifications get
 * discarded, recognized templates become Transactions, and only the genuinely-unrecognized
 * remainder falls through to unparsed_notifications.
 */
class TransactionNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db by lazy { AppDatabase.get(applicationContext) }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val packageName = notification.packageName ?: return

        // Cheap static gate first: ignore anything not in our known monitored set without
        // touching the DB. The DB only decides whether a *known* app is currently enabled.
        // In DEBUG builds we also accept DEBUG_TEST_PACKAGES so injected `adb` notifications
        // (which are attributed to com.android.shell) can exercise this path on an emulator.
        if (packageName !in DefaultData.monitoredPackageNames && packageName !in debugTestPackages) return

        val extras = notification.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        // Prefer big text (full body) over the collapsed text when present.
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()

        // Nothing useful to store (e.g. a silent group summary).
        if (title.isEmpty() && text.isEmpty()) return

        val combined = listOf(title, text).filter { it.isNotEmpty() }.joinToString(" — ")
        val postTime = if (notification.postTime > 0) notification.postTime else System.currentTimeMillis()

        scope.launch {
            // Respect the per-app toggle from the Settings screen. DEBUG test packages are
            // not in the DB, so treat them as always enabled.
            val enabled = db.monitoredAppDao().enabledPackageNames()
            if (packageName !in enabled && packageName !in debugTestPackages) {
                Log.d(TAG, "Skipping notification from disabled app $packageName")
                return@launch
            }

            // Run the parser. OTP messages are dropped; recognized payments become
            // Transactions; everything else is kept for user review.
            when (val result = TransactionParser.parse(packageName, title, text)) {
                is ParseResult.Otp -> {
                    Log.d(TAG, "Ignored OTP/verification notification from $packageName")
                }

                is ParseResult.Parsed -> {
                    val t = result.transaction
                    // Auto-categorize: a user's remembered rule wins; otherwise fall back to the
                    // built-in merchant knowledge engine (Uber→Transport, Zomato→Food, …).
                    val autoCategory = db.merchantRuleDao().categoryFor(t.counterparty)
                        ?: MerchantCategorizer.categoryNameFor(t.counterparty)
                            ?.let { db.categoryDao().idByName(it) }
                    db.transactionDao().insert(
                        TransactionEntity(
                            amount = t.amount,
                            direction = t.direction,
                            counterparty = t.counterparty,
                            categoryId = autoCategory,
                            sourceApp = packageName,
                            accountHint = t.accountHint,
                            timestamp = postTime,
                            rawNotificationText = combined,
                        )
                    )
                    Log.d(TAG, "Parsed ${t.direction} ₹${t.amount} · ${t.counterparty} ($packageName)")
                }

                is ParseResult.Unparsed -> {
                    // Only keep genuinely financial-looking notifications for review. This lets us
                    // monitor broad apps (WhatsApp, Amazon, banks…) without their chat/order/promo
                    // notifications flooding the Review queue.
                    if (amountHint.containsMatchIn(combined)) {
                        db.unparsedNotificationDao().insert(
                            UnparsedNotification(
                                sourceApp = packageName,
                                rawText = combined,
                                timestamp = postTime,
                            )
                        )
                        Log.d(TAG, "Unparsed financial (${result.reason}) from $packageName: $combined")
                    } else {
                        Log.d(TAG, "Ignored non-financial notification from $packageName")
                    }
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "Notification listener disconnected")
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MoneyTrackerNLS"

        /** A notification "looks financial" if it mentions a rupee amount. */
        private val amountHint = Regex("""(?:₹|â‚¹|\brs\.?|\binr)\s?\d""", RegexOption.IGNORE_CASE)

        /**
         * Packages accepted ONLY in debug builds, so notifications injected via
         * `adb shell cmd notification post` (attributed to com.android.shell) can be used to
         * test the capture pipeline on an emulator where real payment apps don't exist.
         * Empty in release builds.
         */
        private val debugTestPackages: Set<String> =
            if (BuildConfig.DEBUG) setOf("com.android.shell") else emptySet()
    }
}
