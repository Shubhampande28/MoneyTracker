package com.moneytracker.analysis

import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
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

    @Test fun estimates_next_charge_about_a_month_out() {
        val sub = SubscriptionDetector.detect(listOf(
            txn("Netflix", 499.0, LocalDate.of(2026, 4, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 5, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 6, 5)),
        )).first()
        val nextDate = Instant.ofEpochMilli(sub.nextChargeEstimate).atZone(ZoneId.systemDefault()).toLocalDate()
        assertTrue("next charge should land in early July", nextDate.isAfter(LocalDate.of(2026, 6, 28)))
        assertTrue(nextDate.isBefore(LocalDate.of(2026, 7, 12)))
    }

    @Test fun flags_modest_price_increase() {
        val sub = SubscriptionDetector.detect(listOf(
            txn("Spotify", 119.0, LocalDate.of(2026, 4, 8)),
            txn("Spotify", 129.0, LocalDate.of(2026, 5, 8)),
            txn("Spotify", 129.0, LocalDate.of(2026, 6, 8)),
        )).first()
        assertEquals(129.0, sub.monthlyAmount, 0.001)
        assertEquals(119.0, sub.firstAmount, 0.001)
        assertTrue(sub.priceIncreased)
    }

    @Test fun stable_price_is_not_flagged() {
        val sub = SubscriptionDetector.detect(listOf(
            txn("Netflix", 499.0, LocalDate.of(2026, 5, 5)),
            txn("Netflix", 499.0, LocalDate.of(2026, 6, 5)),
        )).first()
        assertFalse(sub.priceIncreased)
    }

    @Test fun upcoming_renewals_respects_window() {
        val now = LocalDate.of(2026, 6, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val day = 24L * 60 * 60 * 1000
        val subs = listOf(
            Subscription("Soon", 100.0, 0L, 2, null, nextChargeEstimate = now + 2 * day, firstAmount = 100.0),
            Subscription("Later", 100.0, 0L, 2, null, nextChargeEstimate = now + 20 * day, firstAmount = 100.0),
        )
        val upcoming = SubscriptionDetector.upcomingRenewals(subs, now, withinDays = 5)
        assertEquals(1, upcoming.size)
        assertEquals("Soon", upcoming.first().merchant)
    }
}
