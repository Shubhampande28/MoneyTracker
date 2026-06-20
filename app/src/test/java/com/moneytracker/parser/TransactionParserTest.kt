package com.moneytracker.parser

import com.moneytracker.data.entity.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionParserTest {

    private fun parsed(title: String, text: String = ""): ParsedTransaction {
        val result = TransactionParser.parse("test.pkg", title, text)
        assertTrue("expected Parsed but got $result", result is ParseResult.Parsed)
        return (result as ParseResult.Parsed).transaction
    }

    // ── Core examples from the spec ───────────────────────────────────────────────────────

    @Test
    fun gpay_paid_to_swiggy() {
        val t = parsed("₹450 paid to Swiggy")
        assertEquals(450.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Swiggy", t.counterparty)
    }

    @Test
    fun gpay_you_paid_with_comma() {
        val t = parsed("You paid ₹1,250 to BigBasket")
        assertEquals(1250.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("BigBasket", t.counterparty)
    }

    @Test
    fun gpay_received_from_person() {
        val t = parsed("You received ₹2,000 from Rohan Sharma")
        assertEquals(2000.0, t.amount, 0.001)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("Rohan Sharma", t.counterparty)
    }

    @Test
    fun phonepe_payment_successful() {
        val t = parsed("Payment of ₹1,200 to AMAZON PAY successful")
        assertEquals(1200.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("AMAZON PAY", t.counterparty)
    }

    @Test
    fun phonepe_recharge() {
        val t = parsed("₹399 paid to Jio Recharge")
        assertEquals(399.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Jio Recharge", t.counterparty)
    }

    @Test
    fun paytm_wallet_credit() {
        val t = parsed("You've received ₹500 from Priya in your wallet")
        assertEquals(500.0, t.amount, 0.001)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("Priya", t.counterparty)
    }

    // ── Bank-style alerts with Rs / paise / account hints ─────────────────────────────────

    @Test
    fun icici_debit_with_paise_and_account() {
        val t = parsed("Transaction Alert", "Acct XX1234 debited with Rs 750.00 on 12-06; UPI")
        assertEquals(750.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("A/c XX1234", t.accountHint)
    }

    @Test
    fun hdfc_credit_with_account() {
        val t = parsed("Rs.2,300.00 credited to A/c XX9988 from NEFT")
        assertEquals(2300.0, t.amount, 0.001)
        assertEquals(Direction.CREDIT, t.direction)
        assertEquals("A/c XX9988", t.accountHint)
    }

    @Test
    fun sbi_debit_upi_merchant_tail() {
        val t = parsed("Your a/c XX4567 is debited by Rs 99 for UPI/Zomato")
        assertEquals(99.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Zomato", t.counterparty)
        assertEquals("A/c XX4567", t.accountHint)
    }

    // ── OTP / verification messages must be DISCARDED ─────────────────────────────────────

    @Test
    fun otp_with_amount_is_discarded() {
        // Contains a rupee amount, but it is an OTP — must NOT be parsed as a transaction.
        val r = TransactionParser.parse("test", "123456 is your OTP for transaction of Rs 5000. Do not share.", "")
        assertEquals(ParseResult.Otp, r)
    }

    @Test
    fun otp_one_time_password_phrase() {
        assertEquals(ParseResult.Otp, TransactionParser.parse("test", "Your one-time password is 8842", ""))
    }

    @Test
    fun otp_authorise_payment() {
        assertEquals(ParseResult.Otp, TransactionParser.parse("test", "Use OTP 4567 to authorise payment of ₹2,000", ""))
    }

    @Test
    fun otp_verification_code_phrase() {
        assertEquals(ParseResult.Otp, TransactionParser.parse("test", "5567 is your verification code", ""))
    }

    // ── Unparsed: financial-looking but no template matched ───────────────────────────────

    @Test
    fun promo_without_amount_is_unparsed() {
        val r = TransactionParser.parse("PhonePe", "Get up to 50% cashback this weekend!", "")
        assertTrue(r is ParseResult.Unparsed)
    }

    @Test
    fun amount_without_direction_is_unparsed() {
        val r = TransactionParser.parse("Bank", "Your balance is Rs 5,400", "")
        assertTrue(r is ParseResult.Unparsed)
    }

    @Test
    fun parsed_but_unknown_counterparty_falls_back() {
        // Amount + clear direction but no extractable name → Parsed with "Unknown".
        val t = parsed("Rs 250 debited")
        assertEquals(250.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Unknown", t.counterparty)
    }

    @Test
    fun zomato_order_notification_is_debit() {
        val result = TransactionParser.parse(
            "com.application.zomato",
            "Order confirmed",
            "Your order has been placed for Rs 428. Track it in the app.",
        )
        assertTrue("expected Parsed but got $result", result is ParseResult.Parsed)
        val t = (result as ParseResult.Parsed).transaction
        assertEquals(428.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Zomato", t.counterparty)
    }

    @Test
    fun blinkit_paid_notification_is_debit() {
        val result = TransactionParser.parse(
            "com.grofers.customerapp",
            "Payment successful",
            "Paid Rs 612 for your Blinkit order.",
        )
        assertTrue("expected Parsed but got $result", result is ParseResult.Parsed)
        val t = (result as ParseResult.Parsed).transaction
        assertEquals(612.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Blinkit", t.counterparty)
    }

    @Test
    fun commerce_promo_with_amount_but_no_order_cue_is_unparsed() {
        val result = TransactionParser.parse(
            "com.zeptoconsumerapp",
            "Snacks from Rs 49",
            "Open Zepto for deals near you.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun commerce_failed_payment_is_not_added() {
        val result = TransactionParser.parse(
            "com.application.zomato",
            "Payment failed",
            "Payment of Rs 428 failed. Please try again.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun commerce_pending_payment_is_not_added() {
        val result = TransactionParser.parse(
            "in.swiggy.android",
            "Complete payment",
            "Complete payment of Rs 530 to place your order.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun commerce_discount_offer_is_not_added() {
        val result = TransactionParser.parse(
            "com.grofers.customerapp",
            "Save Rs 200",
            "Use this offer on your next Blinkit order.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun unrealistic_amount_is_not_added() {
        val result = TransactionParser.parse(
            "com.application.zomato",
            "Order confirmed",
            "Your order has been placed for Rs 9999999.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun zomato_tracking_status_with_amount_is_not_added() {
        val result = TransactionParser.parse(
            "com.application.zomato",
            "Preparing your order",
            "On time. Arriving in 17 minutes. Bill total Rs 428.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    @Test
    fun flipkart_purchase_confirmed_is_debit() {
        val result = TransactionParser.parse(
            "com.flipkart.android",
            "Order confirmed",
            "Payment received by Flipkart. Purchase confirmed. Order total ₹2,059.",
        )
        assertTrue("expected Parsed but got $result", result is ParseResult.Parsed)
        val t = (result as ParseResult.Parsed).transaction
        assertEquals(2059.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Flipkart", t.counterparty)
    }

    @Test
    fun uber_paid_ride_is_debit() {
        val result = TransactionParser.parse(
            "com.ubercab",
            "UberRide",
            "You paid ₹132 for your trip.",
        )
        assertTrue("expected Parsed but got $result", result is ParseResult.Parsed)
        val t = (result as ParseResult.Parsed).transaction
        assertEquals(132.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Uber", t.counterparty)
    }

    @Test
    fun uber_payment_request_is_not_added() {
        val result = TransactionParser.parse(
            "com.ubercab",
            "Payment request",
            "Pay now ₹132 to complete your trip payment.",
        )
        assertTrue(result is ParseResult.Unparsed)
    }

    // ── Amount disambiguation: transacted amount vs balance, shorthand suffixes ────────────

    @Test
    fun picks_transacted_amount_not_account_balance() {
        // Two figures: the debit (750) and the available balance (12,000). We want the debit.
        val t = parsed("Bank", "Rs 750 debited from a/c XX1234. Avail bal Rs 12,000.")
        assertEquals(750.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
    }

    @Test
    fun parses_k_shorthand_amount() {
        val t = parsed("₹1.2K paid to Swiggy")
        assertEquals(1200.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
        assertEquals("Swiggy", t.counterparty)
    }

    @Test
    fun parses_lakh_shorthand_amount() {
        val t = parsed("Rs 2L debited for loan EMI")
        assertEquals(200000.0, t.amount, 0.001)
        assertEquals(Direction.DEBIT, t.direction)
    }
}
