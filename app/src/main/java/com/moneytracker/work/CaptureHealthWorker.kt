package com.moneytracker.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.moneytracker.MainActivity
import java.time.Duration

/**
 * Silently checks, every 12h, whether notification capture can still work: that the app still has
 * notification-listener access and isn't being throttled by battery optimization. It only bothers
 * the user with a notification when something is actually broken (listener access revoked), with a
 * one-tap action to fix it. Fully on-device; no network.
 */
class CaptureHealthWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val listenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        val batteryExempt = isIgnoringBatteryOptimizations(ctx)

        // Listener access being off is the only state that fully stops capture — alert on that.
        if (!listenerEnabled) {
            notify(
                ctx,
                title = "Payment capture is paused",
                body = "MoneyTracker lost notification access, so new payments aren't being recorded. Tap to turn it back on.",
            )
        } else if (!batteryExempt) {
            // Capture still works, but background restrictions can delay it. A gentle, non-urgent nudge.
            notify(
                ctx,
                title = "Improve capture reliability",
                body = "Allow MoneyTracker to run in the background so payments are captured without delay. Tap to review.",
            )
        }
        return Result.success()
    }

    private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
    }

    private fun notify(context: Context, title: String, body: String) {
        ensureChannel(context)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return // User hasn't granted POST_NOTIFICATIONS (Android 13+); skip silently.
        }
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "capture_health"
        private const val NOTIF_ID = 1002
        private const val UNIQUE_WORK = "capture_health_check"

        private fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Capture health", NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Warns only if payment capture has stopped working." }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /** Schedules the 12-hourly health check (idempotent — safe to call on every app start). */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CaptureHealthWorker>(Duration.ofHours(12))
                .setInitialDelay(Duration.ofHours(12))
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }
    }
}
