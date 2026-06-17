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
     * The initial set of monitored apps. UPI/bank apps capture payment confirmations; commerce
     * apps capture order/payment notifications for places where the spending intent starts.
     * The user can disable any of these from Settings.
     */
    val monitoredApps: List<MonitoredAppEntity> = listOf(
        // UPI wallets and bank alerts.
        MonitoredAppEntity("com.google.android.apps.nbu.paisa.user", "Google Pay"),
        MonitoredAppEntity("com.phonepe.app", "PhonePe"),
        MonitoredAppEntity("net.one97.paytm", "Paytm"),
        MonitoredAppEntity("com.csam.icici.bank.imobile", "ICICI iMobile"),
        MonitoredAppEntity("com.snapwork.hdfc", "HDFC Bank"),
        MonitoredAppEntity("com.sbi.SBIFreedomPlus", "SBI YONO / Freedom"),

        // Food delivery, grocery and quick commerce.
        MonitoredAppEntity("com.application.zomato", "Zomato"),
        MonitoredAppEntity("in.swiggy.android", "Swiggy"),
        MonitoredAppEntity("com.grofers.customerapp", "Blinkit"),
        MonitoredAppEntity("com.zeptoconsumerapp", "Zepto"),
        MonitoredAppEntity("com.bigbasket.mobileapp", "BigBasket"),
        MonitoredAppEntity("com.dunzo.user", "Dunzo"),
        MonitoredAppEntity("com.licious", "Licious"),
        MonitoredAppEntity("com.milkbasket.app", "MilkBasket"),
        MonitoredAppEntity("app.countrydelight.in.countrydelight", "Country Delight"),

        // Shopping and retail.
        MonitoredAppEntity("in.amazon.mShop.android.shopping", "Amazon"),
        MonitoredAppEntity("com.flipkart.android", "Flipkart"),
        MonitoredAppEntity("com.myntra.android", "Myntra"),
        MonitoredAppEntity("com.ril.ajio", "AJIO"),
        MonitoredAppEntity("com.fsn.nykaa", "Nykaa"),
        MonitoredAppEntity("com.meesho.supply", "Meesho"),
        MonitoredAppEntity("com.tatadigital.tcp", "Tata Neu"),
        MonitoredAppEntity("com.jpl.jiomart", "JioMart"),
        MonitoredAppEntity("com.croma.app", "Croma"),

        // Travel and mobility.
        MonitoredAppEntity("com.ubercab", "Uber"),
        MonitoredAppEntity("com.olacabs.customer", "Ola"),
        MonitoredAppEntity("com.rapido.passenger", "Rapido"),
        MonitoredAppEntity("com.makemytrip", "MakeMyTrip"),
        MonitoredAppEntity("com.goibibo", "Goibibo"),
        MonitoredAppEntity("com.irctc.air", "IRCTC Rail Connect"),
        MonitoredAppEntity("in.redbus.android", "redBus"),

        // Entertainment, health and bills where paid confirmations are common.
        MonitoredAppEntity("com.bt.bms", "BookMyShow"),
        MonitoredAppEntity("com.netflix.mediaclient", "Netflix"),
        MonitoredAppEntity("com.spotify.music", "Spotify"),
        MonitoredAppEntity("com.apollo.patientapp", "Apollo 24/7"),
        MonitoredAppEntity("com.phonegap.rxpal", "PharmEasy"),
        MonitoredAppEntity("com.aranoah.healthkart.plus", "Tata 1mg"),
        MonitoredAppEntity("com.mobikwik_new", "MobiKwik"),
        MonitoredAppEntity("com.freecharge.android", "Freecharge"),
    )

    /** Convenience set of package names for fast membership checks. */
    val monitoredPackageNames: Set<String> = monitoredApps.map { it.packageName }.toSet()
}
