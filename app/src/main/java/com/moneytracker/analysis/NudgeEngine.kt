package com.moneytracker.analysis

import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

enum class NudgeTone { POSITIVE, WARNING, NEUTRAL }

/** A single on-device insight card. */
data class Nudge(val emoji: String, val title: String, val body: String, val tone: NudgeTone)

/**
 * Produces a small feed of "smart nudges" entirely from local data — budget alerts, week-over-week
 * spend, subscriptions, top category, biggest spend, and new merchants. Pure Kotlin / unit-tested.
 */
object NudgeEngine {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private fun dateOf(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
    private val inr = NumberFormat.getNumberInstance(Locale("en", "IN")).apply { maximumFractionDigits = 0 }
    private fun money(v: Double) = "₹" + inr.format(v)

    fun nudges(
        today: LocalDate,
        transactions: List<TransactionEntity>,
        categories: List<Category>,
        budgets: List<Budget>,
        subscriptions: List<Subscription>,
    ): List<Nudge> {
        val out = mutableListOf<Nudge>()
        val byId = categories.associateBy { it.id }
        val debits = transactions.filter { it.direction == Direction.DEBIT }
        val month = YearMonth.from(today)
        val monthDebits = debits.filter { YearMonth.from(dateOf(it.timestamp)) == month }
        val spendByCat = monthDebits.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amount } }

        // 1) Budget alerts (warnings first).
        budgets.sortedByDescending { (spendByCat[it.categoryId] ?: 0.0) / it.monthlyLimit }.forEach { b ->
            val cat = byId[b.categoryId] ?: return@forEach
            val spent = spendByCat[b.categoryId] ?: 0.0
            val ratio = if (b.monthlyLimit > 0) spent / b.monthlyLimit else 0.0
            when {
                ratio > 1.0 -> out += Nudge("🚨", "Over budget · ${cat.name}", "${money(spent)} spent of ${money(b.monthlyLimit)} this month", NudgeTone.WARNING)
                ratio >= 0.8 -> out += Nudge("⚠️", "Almost at budget · ${cat.name}", "${money(spent)} of ${money(b.monthlyLimit)} used", NudgeTone.WARNING)
            }
        }

        // 2) This week vs last week.
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        fun inRange(d: LocalDate, start: LocalDate) = !d.isBefore(start) && d.isBefore(start.plusWeeks(1))
        val thisWeek = debits.filter { inRange(dateOf(it.timestamp), monday) }.sumOf { it.amount }
        val lastWeek = debits.filter { inRange(dateOf(it.timestamp), monday.minusWeeks(1)) }.sumOf { it.amount }
        if (thisWeek > 0 || lastWeek > 0) {
            val delta = thisWeek - lastWeek
            val (emoji, tone, tail) = when {
                lastWeek == 0.0 -> Triple("📊", NudgeTone.NEUTRAL, "first week of spends")
                delta > 0 -> Triple("📈", NudgeTone.WARNING, "${money(abs(delta))} more than last week")
                delta < 0 -> Triple("📉", NudgeTone.POSITIVE, "${money(abs(delta))} less than last week 👏")
                else -> Triple("📊", NudgeTone.NEUTRAL, "same as last week")
            }
            out += Nudge(emoji, "This week: ${money(thisWeek)}", tail, tone)
        }

        // 3) Subscriptions.
        if (subscriptions.isNotEmpty()) {
            out += Nudge("🔁", "${subscriptions.size} subscriptions", "About ${money(SubscriptionDetector.monthlyTotal(subscriptions))}/month", NudgeTone.NEUTRAL)
        }

        // 3b) Upcoming renewal within the next 5 days.
        subscriptions
            .filter { val d = dateOf(it.nextChargeEstimate); !d.isBefore(today) && !d.isAfter(today.plusDays(5)) }
            .minByOrNull { it.nextChargeEstimate }
            ?.let { sub ->
                val whenText = when (val days = ChronoUnit.DAYS.between(today, dateOf(sub.nextChargeEstimate))) {
                    0L -> "today"
                    1L -> "tomorrow"
                    else -> "in $days days"
                }
                out += Nudge("📅", "Renewal coming up", "${sub.merchant} · ${money(sub.monthlyAmount)} $whenText", NudgeTone.WARNING)
            }

        // 3c) A subscription whose price went up.
        subscriptions.filter { it.priceIncreased }.maxByOrNull { it.monthlyAmount - it.firstAmount }?.let { sub ->
            out += Nudge("📈", "Subscription price up", "${sub.merchant} rose from ${money(sub.firstAmount)} to ${money(sub.monthlyAmount)}", NudgeTone.WARNING)
        }

        // 4) Top category this month.
        spendByCat.entries.maxByOrNull { it.value }?.let { (catId, amt) ->
            if (amt > 0) {
                val name = catId?.let { byId[it]?.name } ?: "Uncategorized"
                out += Nudge("🏆", "Top category: $name", "${money(amt)} this month", NudgeTone.NEUTRAL)
            }
        }

        // 5) Biggest single spend this month.
        monthDebits.maxByOrNull { it.amount }?.let {
            out += Nudge("💸", "Biggest spend", "${money(it.amount)} to ${it.counterparty.ifBlank { "Unknown" }}", NudgeTone.NEUTRAL)
        }

        // 6) New merchant in the last 7 days (first-ever charge is recent).
        val firstSeen = debits.groupBy { it.counterparty }.mapValues { e -> e.value.minOf { it.timestamp } }
        firstSeen.filter { (m, ts) -> m.isNotBlank() && m != "Unknown" && !dateOf(ts).isBefore(today.minusDays(7)) }
            .maxByOrNull { it.value }?.let { (merchant, _) ->
                out += Nudge("✨", "New merchant", "First time paying $merchant", NudgeTone.NEUTRAL)
            }

        return out
    }
}
