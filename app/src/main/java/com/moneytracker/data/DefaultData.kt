package com.moneytracker.data

import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.MonitoredAppEntity

/** Seed data inserted when the database is first created. */
object DefaultData {

    val categories: List<Category> = listOf(
        Category(name = "Food", icon = "🍔"),            // 🍔
        Category(name = "Shopping", icon = "🛒"),        // 🛒
        Category(name = "Transport", icon = "🚕"),       // 🚕
        Category(name = "Bills & Utilities", icon = "💡"),// 💡
        Category(name = "Entertainment", icon = "🎬"),   // 🎬
        Category(name = "Transfers", icon = "🔄"),       // 🔄
        Category(name = "Healthcare", icon = "🏥"),      // 🏥
        Category(name = "Other", icon = "📌"),           // 📌
    )

    /**
     * The initial set of monitored apps. UPI apps + a few major bank apps.
     * The user can disable any of these (or, later, we can extend the list) from Settings.
     */
    val monitoredApps: List<MonitoredAppEntity> = listOf(
        MonitoredAppEntity("com.google.android.apps.nbu.paisa.user", "Google Pay"),
        MonitoredAppEntity("com.phonepe.app", "PhonePe"),
        MonitoredAppEntity("net.one97.paytm", "Paytm"),
        MonitoredAppEntity("com.csam.icici.bank.imobile", "ICICI iMobile"),
        MonitoredAppEntity("com.snapwork.hdfc", "HDFC Bank"),
        MonitoredAppEntity("com.sbi.SBIFreedomPlus", "SBI YONO / Freedom"),
    )

    /** Convenience set of package names for fast membership checks. */
    val monitoredPackageNames: Set<String> = monitoredApps.map { it.packageName }.toSet()
}
