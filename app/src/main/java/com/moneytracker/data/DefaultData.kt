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
        // UPI apps & wallets.
        MonitoredAppEntity("com.google.android.apps.nbu.paisa.user", "Google Pay"),
        MonitoredAppEntity("com.phonepe.app", "PhonePe"),
        MonitoredAppEntity("net.one97.paytm", "Paytm"),
        MonitoredAppEntity("in.org.npci.upiapp", "BHIM"),
        MonitoredAppEntity("com.dreamplug.androidapp", "CRED"),
        MonitoredAppEntity("com.whatsapp", "WhatsApp Pay"),
        MonitoredAppEntity("com.mobikwik_new", "MobiKwik"),
        MonitoredAppEntity("com.freecharge.android", "Freecharge"),
        MonitoredAppEntity("com.samsung.android.spay", "Samsung Wallet"),
        MonitoredAppEntity("com.myairtelapp", "Airtel Thanks"),
        MonitoredAppEntity("com.jio.myjio", "MyJio / JioMoney"),
        MonitoredAppEntity("money.super.payments", "Super.Money"),
        MonitoredAppEntity("com.fampay.in", "FamPay"),
        MonitoredAppEntity("com.cheq.retail", "CheQ"),

        // Neobanks.
        MonitoredAppEntity("com.epifi.paisa", "Fi Money"),
        MonitoredAppEntity("money.jupiter", "Jupiter"),
        MonitoredAppEntity("in.slice.android", "Slice"),
        MonitoredAppEntity("com.naviapp", "Navi"),

        // Banks (mobile banking + UPI handles).
        MonitoredAppEntity("com.csam.icici.bank.imobile", "ICICI iMobile"),
        MonitoredAppEntity("com.icicibank.pockets", "ICICI Pockets"),
        MonitoredAppEntity("com.snapwork.hdfc", "HDFC Bank"),
        MonitoredAppEntity("com.enstage.wibmo.hdfc", "HDFC PayZapp"),
        MonitoredAppEntity("com.sbi.SBIFreedomPlus", "SBI YONO / Freedom"),
        MonitoredAppEntity("com.sbi.upi", "SBI Pay"),
        MonitoredAppEntity("com.sbi.lotusintouch", "SBI YONO"),
        MonitoredAppEntity("com.axis.mobile", "Axis Mobile"),
        MonitoredAppEntity("com.upi.axispay", "Axis Pay"),
        MonitoredAppEntity("com.msf.kbank.mobile", "Kotak"),
        MonitoredAppEntity("com.bankofbaroda.upi", "Bank of Baroda"),
        MonitoredAppEntity("com.canarabank.mobility", "Canara ai1"),
        MonitoredAppEntity("com.fss.pnbpsp", "PNB"),
        MonitoredAppEntity("com.idfcfirstbank.optimus", "IDFC FIRST"),
        MonitoredAppEntity("com.YesBank", "Yes Bank"),
        MonitoredAppEntity("com.rblbank.mobank", "RBL Bank"),
        MonitoredAppEntity("com.dbs.in.digitalbank", "DBS digibank"),
        MonitoredAppEntity("com.upi.federalbank.org.lotza", "Federal Bank"),
        MonitoredAppEntity("com.mgs.induspsp", "IndusInd"),
        MonitoredAppEntity("com.SIBMobile", "South Indian Bank"),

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
        MonitoredAppEntity("in.dmart", "DMart Ready"),
        MonitoredAppEntity("com.urbanclap.urbanclap", "Urban Company"),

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
        MonitoredAppEntity("com.magicpin.local", "Magicpin"),

        // Travel and mobility.
        MonitoredAppEntity("com.ubercab", "Uber"),
        MonitoredAppEntity("com.olacabs.customer", "Ola"),
        MonitoredAppEntity("com.rapido.passenger", "Rapido"),
        MonitoredAppEntity("com.theporter.android.customerapp", "Porter"),
        MonitoredAppEntity("in.juspay.nammayatri", "Namma Yatri"),
        MonitoredAppEntity("com.blusmart.rider", "BluSmart"),
        MonitoredAppEntity("com.makemytrip", "MakeMyTrip"),
        MonitoredAppEntity("com.goibibo", "Goibibo"),
        MonitoredAppEntity("com.easemytrip.android", "EaseMyTrip"),
        MonitoredAppEntity("com.cleartrip.android", "Cleartrip"),
        MonitoredAppEntity("com.ixigo", "ixigo"),
        MonitoredAppEntity("com.irctc.air", "IRCTC Rail Connect"),
        MonitoredAppEntity("in.redbus.android", "redBus"),

        // Entertainment, health and bills where paid confirmations are common.
        MonitoredAppEntity("com.bt.bms", "BookMyShow"),
        MonitoredAppEntity("com.faasoos.mobile", "EatSure / Faasos"),
        MonitoredAppEntity("com.Dominos", "Domino's"),
        MonitoredAppEntity("com.yum.kfc", "KFC"),
        MonitoredAppEntity("com.netflix.mediaclient", "Netflix"),
        MonitoredAppEntity("com.spotify.music", "Spotify"),
        MonitoredAppEntity("com.apollo.patientapp", "Apollo 24/7"),
        MonitoredAppEntity("com.phonegap.rxpal", "PharmEasy"),
        MonitoredAppEntity("com.aranoah.healthkart.plus", "Tata 1mg"),
        MonitoredAppEntity("com.NetmedsMarketplace.Netmeds", "Netmeds"),
        MonitoredAppEntity("com.practo.fabric", "Practo"),
    )

    /** Convenience set of package names for fast membership checks. */
    val monitoredPackageNames: Set<String> = monitoredApps.map { it.packageName }.toSet()
}
