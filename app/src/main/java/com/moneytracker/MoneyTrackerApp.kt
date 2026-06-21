package com.moneytracker

import android.app.Application
import com.moneytracker.data.AppDatabase
import com.moneytracker.work.CaptureHealthWorker
import com.moneytracker.work.SpendNudgeWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MoneyTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.get(this)
        // Seed defaults if missing (also self-heals after a destructive migration).
        CoroutineScope(Dispatchers.IO).launch { AppDatabase.ensureSeeded(db) }
        // Schedule the on-device weekly spend nudge (idempotent).
        SpendNudgeWorker.schedule(this)
        // Schedule the 12-hourly capture-health check (idempotent).
        CaptureHealthWorker.schedule(this)
    }
}
