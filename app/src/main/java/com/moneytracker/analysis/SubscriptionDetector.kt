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
)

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

                val latest = charges.maxBy { it.timestamp }
                Subscription(
                    merchant = merchant,
                    monthlyAmount = latest.amount,
                    lastChargedAt = latest.timestamp,
                    occurrences = charges.size,
                    categoryId = latest.categoryId,
                )
            }
            .sortedByDescending { it.monthlyAmount }

    /** Estimated total monthly spend on subscriptions. */
    fun monthlyTotal(subs: List<Subscription>): Double = subs.sumOf { it.monthlyAmount }
}
