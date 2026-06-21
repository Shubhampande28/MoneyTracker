package com.moneytracker.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.moneytracker.BuildConfig
import com.moneytracker.data.AppDatabase
import com.moneytracker.data.DefaultData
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

        val postTime = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis()
        val notificationKey = sbn.key

        scope.launch {
            val enabled = db.monitoredAppDao().enabledPackageNames()
            if (packageName !in enabled && packageName !in debugTestPackages) {
                Log.d(TAG, "Skipping notification from disabled app $packageName")
                return@launch
            }
            TransactionCapture.capture(
                db = db,
                source = packageName,
                title = title,
                body = text,
                timestamp = postTime,
                dedupeKey = notificationKey,
                reason = reason,
            )
        }
    }

    companion object {
        private const val TAG = "MoneyTrackerNLS"

        private val debugTestPackages: Set<String> =
            if (BuildConfig.DEBUG) setOf("com.android.shell") else emptySet()
    }
}
