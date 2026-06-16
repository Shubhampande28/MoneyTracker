package com.moneytracker.analysis

import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SubscriptionDetectorTest {

    private fun txn(merchant: String, amount: Double, date: LocalDate) = TransactionEntity(
        amount = amount, direction = Direction.DEBIT, counterparty = merchant,
        sourceApp = "test", timestamp = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        rawNotificationText = "",
    )

    @Test fun detects_monthly_subscription() {
        val txns = listOf(
            txn("Netflix", 499.0, LocalDate.of(2026, 4, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 5, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 6, 5)),
        )
        val subs = SubscriptionDetector.detect(txns)
        assertEquals(1, subs.size)
        assertEquals("Netflix", subs[0].merchant)
        assertEquals(499.0, subs[0].monthlyAmount, 0.001)
        assertEquals(3, subs[0].occurrences)
    }

    @Test fun ignores_single_charge() {
        val subs = SubscriptionDetector.detect(listOf(txn("Amazon", 1200.0, LocalDate.of(2026, 6, 1))))
        assertTrue(subs.isEmpty())
    }

    @Test fun ignores_two_charges_same_month() {
        val subs = SubscriptionDetector.detect(listOf(
            txn("Swiggy", 300.0, LocalDate.of(2026, 6, 1)),
            txn("Swiggy", 300.0, LocalDate.of(2026, 6, 15)),
        ))
        assertTrue("two charges in one month is not a subscription", subs.isEmpty())
    }

    @Test fun ignores_wildly_varying_amounts() {
        val subs = SubscriptionDetector.detect(listOf(
            txn("Swiggy", 300.0, LocalDate.of(2026, 5, 1)),
            txn("Swiggy", 1500.0, LocalDate.of(2026, 6, 1)),
        ))
        assertTrue(subs.isEmpty())
    }

    @Test fun monthly_total_sums() {
        val subs = SubscriptionDetector.detect(listOf(
            txn("Netflix", 499.0, LocalDate.of(2026, 5, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 6, 5)),
            txn("Spotify", 119.0, LocalDate.of(2026, 5, 8)),
            txn("Spotify", 119.0, LocalDate.of(2026, 6, 8)),
        ))
        assertEquals(2, subs.size)
        assertEquals(618.0, SubscriptionDetector.monthlyTotal(subs), 0.001)
    }
}
