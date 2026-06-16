package com.moneytracker.data

import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.MonitoredAppEntity

/** Seed data inserted when the database is first created. */
object DefaultData {

    val categories: List<Category> = listOf(
        Category(name = "Food", icon = "🍔", color = 0xFFFF6B8A),
        Category(name = "Shopping", icon = "🛒", color = 0xFF8A7CFF),
        Category(name = "Transport", icon = "🚕", color = 0xFFE9C46A),
        Category(name = "Bills & Utilities", icon = "💡", color = 0xFF5AC8FA),
        Category(name = "Entertainment", icon = "🎬", color = 0xFFB388FF),
        Category(name = "Transfers", icon = "🔄", color = 0xFF53E0A3),
        Category(name = "Healthcare", icon = "🏥", color = 0xFF7DD3C0),
        Category(name = "Other", icon = "📌", color = 0xFF9D9AB8),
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
