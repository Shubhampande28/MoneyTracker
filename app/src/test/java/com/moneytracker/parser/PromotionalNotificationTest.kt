package com.moneytracker.parser

import org.junit.Assert.assertTrue
import org.junit.Test

class PromotionalNotificationTest {

    @Test
    fun upi_cashback_credit_is_not_auto_added() {
        val result = TransactionParser.parse(
            "com.google.android.apps.nbu.paisa.user",
            "Cashback received",
            "You received Rs 25 cashback on your last UPI payment.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun sponsored_discount_notification_is_not_auto_added() {
        val result = TransactionParser.parse(
            "com.application.zomato",
            "Sponsored offer",
            "Get Rs 150 discount on your next order. Limited time deal.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun bank_reward_ad_is_not_auto_added() {
        val result = TransactionParser.parse(
            "com.snapwork.hdfc",
            "Reward unlocked",
            "Earn Rs 500 cashback when you pay with your card today.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }
}
