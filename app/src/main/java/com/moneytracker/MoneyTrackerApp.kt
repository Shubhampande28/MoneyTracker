package com.moneytracker

import android.app.Application
import com.moneytracker.data.AppDatabase
import com.moneytracker.work.SpendNudgeWorker

class MoneyTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Eagerly create/seed the database so the first captured notification has somewhere
        // to go even before any UI screen is opened.
        AppDatabase.get(this)
        // Schedule the on-device weekly spend nudge (idempotent).
        SpendNudgeWorker.schedule(this)
    }
}
