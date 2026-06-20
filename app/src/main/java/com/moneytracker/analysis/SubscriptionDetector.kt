package com.moneytracker.analysis

import com.moneytracker.data.entity.TransactionEntity
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/** A detected recurring charge (e.g. Netflix every month). */
data class Subscription(
    val merchant: String,
    val monthlyAmount: Double,
    val lastChargedAt: Long,
    val occurrences: Int,
    val categoryId: Long?,
    /** Projected date of the next charge, epoch millis (last charge + average interval). */
    val nextChargeEstimate: Long = lastChargedAt,
    /** Earliest observed amount, so callers can flag price hikes. */
    val firstAmount: Double = monthlyAmount,
) {
    /** True when the latest charge is meaningfully higher than the first one (>5% and >₹5). */
    val priceIncreased: Boolean
        get() = monthlyAmount > firstAmount * 1.05 && monthlyAmount - firstAmount > 5.0
}

/**
 * Finds subscriptions purely from spend history: a merchant charged in ≥2 distinct months with
 * consistent amounts is treated as recurring. No network, no hard-coded brand list required
 * (though known brands like Netflix naturally surface once they've billed twice).
 */
object SubscriptionDetector {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun month(ts: Long) = YearMonth.from(Instant.ofEpochMilli(ts).atZone(zone).toLocalDate())

    fun detect(debits: List<TransactionEntity>): List<Subscription> =
        debits
            .filter { it.counterparty.isNotBlank() && it.counterparty != "Unknown" }
            .groupBy { it.counterparty }
            .mapNotNull { (merchant, charges) ->
                if (charges.size < 2) return@mapNotNull null
                val months = charges.map { month(it.timestamp) }.distinct()
                if (months.size < 2) return@mapNotNull null // multiple charges in one month ≠ subscription

                val amounts = charges.map { it.amount }
                val lo = amounts.min(); val hi = amounts.max()
                val consistent = (hi - lo) <= 10.0 || hi <= lo * 1.2 // within ₹10 or 20%
                if (!consistent) return@mapNotNull null

                val sorted = charges.sortedBy { it.timestamp }
                val latest = sorted.last()
                Subscription(
                    merchant = merchant,
                    monthlyAmount = latest.amount,
                    lastChargedAt = latest.timestamp,
                    occurrences = charges.size,
                    categoryId = latest.categoryId,
                    nextChargeEstimate = latest.timestamp + averageIntervalMillis(sorted),
                    firstAmount = sorted.first().amount,
                )
            }
            .sortedByDescending { it.monthlyAmount }

    /** Average gap between consecutive charges, defaulting to ~30 days when only one interval. */
    private fun averageIntervalMillis(sortedCharges: List<TransactionEntity>): Long {
        val gaps = sortedCharges.zipWithNext { a, b -> b.timestamp - a.timestamp }.filter { it > 0 }
        return if (gaps.isEmpty()) THIRTY_DAYS_MILLIS else gaps.average().toLong()
    }

    private const val THIRTY_DAYS_MILLIS = 30L * 24 * 60 * 60 * 1000

    /** Estimated total monthly spend on subscriptions. */
    fun monthlyTotal(subs: List<Subscription>): Double = subs.sumOf { it.monthlyAmount }

    /** Subscriptions whose next charge falls within [withinDays] of [now], soonest first. */
    fun upcomingRenewals(subs: List<Subscription>, now: Long, withinDays: Int = 5): List<Subscription> {
        val horizon = now + withinDays.toLong() * 24 * 60 * 60 * 1000
        return subs.filter { it.nextChargeEstimate in now..horizon }.sortedBy { it.nextChargeEstimate }
    }
}
