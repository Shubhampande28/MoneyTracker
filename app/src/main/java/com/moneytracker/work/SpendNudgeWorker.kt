package com.moneytracker.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.moneytracker.MainActivity
import com.moneytracker.data.MoneyRepository
import com.moneytracker.ui.formatRupees
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.time.DayOfWeek
import kotlin.math.abs

/**
 * Runs weekly, fully on-device: compares this week's spend to last week's and posts a local
 * notification. No network involved — all computation comes from the local Room database.
 */
class SpendNudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = MoneyRepository(applicationContext)
        val (lwStart, lwEnd) = MoneyRepository.lastWeekRange()
        val (wkStart, wkEnd) = MoneyRepository.weekRange()
        val lastWeek = repo.totalSpentBetween(lwStart, lwEnd)
        val thisWeek = repo.totalSpentBetween(wkStart, wkEnd)

        // Nothing to say if there was no activity at all.
        if (thisWeek == 0.0 && lastWeek == 0.0) return Result.success()

        val delta = thisWeek - lastWeek
        val body = when {
            delta > 0 -> "You spent ${formatRupees(thisWeek)} this week — ${formatRupees(abs(delta))} more than last week."
            delta < 0 -> "You spent ${formatRupees(thisWeek)} this week — ${formatRupees(abs(delta))} less than last week. 👏"
            else -> "You spent ${formatRupees(thisWeek)} this week, same as last week."
        }
        notify(applicationContext, body)
        return Result.success()
    }

    private fun notify(context: Context, body: String) {
        ensureChannel(context)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return // User hasn't granted POST_NOTIFICATIONS (Android 13+); skip silently.
        }
        val openApp = android.app.PendingIntent.getActivity(
            context, 0,
            android.content.Intent(context, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your weekly spending")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
    }

    companion object {
        private const val CHANNEL_ID = "weekly_spend"
        private const val NOTIF_ID = 1001
        private const val UNIQUE_WORK = "weekly_spend_nudge"

        private fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Weekly spending summary", NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "A weekly on-device summary of your spending." }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /** Schedules the weekly job (idempotent — safe to call on every app start). */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SpendNudgeWorker>(Duration.ofDays(7))
                .setInitialDelay(initialDelay())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, request,
            )
        }

        /** Delay until the next Monday 09:00 local time. */
        private fun initialDelay(): Duration {
            val now = LocalDateTime.now()
            var next = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).with(LocalTime.of(9, 0))
            if (!next.isAfter(now)) next = next.plusWeeks(1)
            return Duration.between(now, next)
        }
    }
}
