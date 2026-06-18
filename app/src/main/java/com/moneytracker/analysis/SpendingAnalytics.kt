package com.moneytracker.analysis

import com.moneytracker.data.entity.TransactionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** On-device analytics derived purely from local transactions (no network). */
object SpendingAnalytics {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun hour(ts: Long) = Instant.ofEpochMilli(ts).atZone(zone).hour

    data class Bucket(val label: String, val amount: Double)

    /** Spend split across Morning / Afternoon / Evening / Night. */
    fun timeOfDay(debits: List<TransactionEntity>): List<Bucket> {
        var m = 0.0; var a = 0.0; var e = 0.0; var n = 0.0
        debits.forEach {
            when (hour(it.timestamp)) {
                in 5..11 -> m += it.amount
                in 12..16 -> a += it.amount
                in 17..20 -> e += it.amount
                else -> n += it.amount
            }
        }
        return listOf(Bucket("Morning", m), Bucket("Afternoon", a), Bucket("Evening", e), Bucket("Night", n))
    }

    data class AppUse(val name: String, val amount: Double, val count: Int)

    fun appUsage(debits: List<TransactionEntity>): List<AppUse> =
        debits.groupBy { it.sourceApp }
            .map { (pkg, list) -> AppUse(appDisplayName(pkg), list.sumOf { it.amount }, list.size) }
            .sortedByDescending { it.amount }

    /** Straight-line projection of this month's spend to month end. */
    fun forecast(monthDebits: List<TransactionEntity>, today: LocalDate): Double {
        val spent = monthDebits.sumOf { it.amount }
        val daysInMonth = YearMonth.from(today).lengthOfMonth()
        val elapsed = if (YearMonth.from(today) == YearMonth.now()) today.dayOfMonth else daysInMonth
        if (elapsed <= 0) return spent
        return spent / elapsed * daysInMonth
    }

    fun appDisplayName(pkg: String): String = when (pkg) {
        "com.google.android.apps.nbu.paisa.user" -> "Google Pay"
        "com.phonepe.app" -> "PhonePe"
        "net.one97.paytm" -> "Paytm"
        "com.csam.icici.bank.imobile" -> "ICICI iMobile"
        "com.snapwork.hdfc" -> "HDFC Bank"
        "com.sbi.SBIFreedomPlus" -> "SBI YONO"
        "manual" -> "Added manually"
        "com.android.shell" -> "Test"
        else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
