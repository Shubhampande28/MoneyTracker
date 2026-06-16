package com.moneytracker.analysis

import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class NudgeEngineTest {

    private val today = LocalDate.of(2026, 6, 16)
    private fun txn(merchant: String, amount: Double, date: LocalDate, catId: Long? = null) = TransactionEntity(
        amount = amount, direction = Direction.DEBIT, counterparty = merchant, categoryId = catId,
        sourceApp = "test", timestamp = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        rawNotificationText = "",
    )

    private val food = Category(id = 1, name = "Food", icon = "🍔")

    @Test fun over_budget_produces_warning() {
        val txns = listOf(txn("Swiggy", 6000.0, today, catId = 1))
        val nudges = NudgeEngine.nudges(today, txns, listOf(food), listOf(Budget(1, 5000.0)), emptyList())
        assertTrue(nudges.any { it.tone == NudgeTone.WARNING && it.title.contains("Over budget") })
    }

    @Test fun subscriptions_nudge_present() {
        val subs = listOf(Subscription("Netflix", 499.0, 0L, 3, null))
        val nudges = NudgeEngine.nudges(today, listOf(txn("X", 10.0, today)), listOf(food), emptyList(), subs)
        assertTrue(nudges.any { it.emoji == "🔁" && it.title.contains("subscription") })
    }

    @Test fun empty_history_yields_no_crash() {
        val nudges = NudgeEngine.nudges(today, emptyList(), listOf(food), emptyList(), emptyList())
        assertTrue(nudges.isEmpty() || nudges.all { it.title.isNotBlank() })
    }

    @Test fun biggest_spend_and_top_category_surface() {
        val txns = listOf(
            txn("Apollo", 850.0, today, catId = 1),
            txn("Zomato", 200.0, today, catId = 1),
        )
        val nudges = NudgeEngine.nudges(today, txns, listOf(food), emptyList(), emptyList())
        assertTrue(nudges.any { it.title.contains("Biggest spend") })
        assertTrue(nudges.any { it.title.contains("Top category") })
    }
}
