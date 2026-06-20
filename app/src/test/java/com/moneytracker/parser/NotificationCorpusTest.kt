package com.moneytracker.parser

import com.moneytracker.data.entity.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A broad, real-world-shaped corpus of payment / bank / card / commerce notifications, plus the
 * promos, OTPs, balance pings and failed/pending messages that MUST NOT become transactions.
 *
 * These are encoded from the well-known notification formats of Indian UPI apps, banks, cards and
 * commerce apps (live notification text is device-private and not published in a structured form
 * anywhere, so it can't be scraped). Add new real samples here as they are observed — every case
 * is a one-liner and the helpers below keep it terse. The goal is "capture everything, invent
 * nothing": positives assert amount (+ direction, + name where cleanly extractable); negatives
 * assert the parser refuses to auto-create a transaction.
 */
class NotificationCorpusTest {

    // ── Helpers ───────────────────────────────────────────────────────────────────────────

    private fun assertDebit(pkg: String, title: String, text: String = "", amount: Double, name: String? = null) {
        val r = TransactionParser.parse(pkg, title, text)
        assertTrue("expected DEBIT Parsed for [$title | $text] but got $r", r is ParseResult.Parsed)
        val t = (r as ParseResult.Parsed).transaction
        assertEquals("amount for [$title | $text]", amount, t.amount, 0.001)
        assertEquals("direction for [$title | $text]", Direction.DEBIT, t.direction)
        if (name != null) assertEquals("counterparty for [$title | $text]", name, t.counterparty)
    }

    private fun assertCredit(pkg: String, title: String, text: String = "", amount: Double, name: String? = null) {
        val r = TransactionParser.parse(pkg, title, text)
        assertTrue("expected CREDIT Parsed for [$title | $text] but got $r", r is ParseResult.Parsed)
        val t = (r as ParseResult.Parsed).transaction
        assertEquals("amount for [$title | $text]", amount, t.amount, 0.001)
        assertEquals("direction for [$title | $text]", Direction.CREDIT, t.direction)
        if (name != null) assertEquals("counterparty for [$title | $text]", name, t.counterparty)
    }

    /** Must NOT be auto-captured: either discarded (OTP) or routed to review (Unparsed). */
    private fun assertRejected(pkg: String, title: String, text: String = "") {
        val r = TransactionParser.parse(pkg, title, text)
        assertTrue("expected rejected for [$title | $text] but got $r", r is ParseResult.Unparsed || r is ParseResult.Otp)
    }

    private fun assertOtp(pkg: String, title: String, text: String = "") {
        assertEquals("expected OTP for [$title | $text]", ParseResult.Otp, TransactionParser.parse(pkg, title, text))
    }

    // Package handles used below.
    private val gpay = "com.google.android.apps.nbu.paisa.user"
    private val phonepe = "com.phonepe.app"
    private val paytm = "net.one97.paytm"
    private val cred = "com.dreamplug.androidapp"
    private val bhim = "in.org.npci.upiapp"
    private val whatsapp = "com.whatsapp"
    private val hdfc = "com.snapwork.hdfc"
    private val sbi = "com.sbi.SBIFreedomPlus"
    private val icici = "com.csam.icici.bank.imobile"
    private val axis = "com.axis.mobile"
    private val kotak = "com.msf.kbank.mobile"

    // ── UPI debits (Google Pay / PhonePe / Paytm / CRED / BHIM / WhatsApp Pay) ─────────────

    @Test fun upi_debits() {
        assertDebit(gpay, "₹450 paid to Swiggy", amount = 450.0, name = "Swiggy")
        assertDebit(gpay, "You paid ₹1,250 to BigBasket", amount = 1250.0, name = "BigBasket")
        assertDebit(gpay, "₹2,500 paid to Reliance Fresh", amount = 2500.0, name = "Reliance Fresh")
        assertDebit(gpay, "Paid ₹89 to Auto Driver", amount = 89.0)
        assertDebit(gpay, "₹15,000 paid to Rahul Verma", amount = 15000.0, name = "Rahul Verma")
        assertDebit(gpay, "You paid ₹1.2K to Croma", amount = 1200.0, name = "Croma")
        assertDebit(gpay, "Money sent", "₹500 sent to Mom", amount = 500.0, name = "Mom")
        assertDebit(phonepe, "Payment of ₹1,200 to AMAZON PAY successful", amount = 1200.0, name = "AMAZON PAY")
        assertDebit(phonepe, "₹399 paid to Jio Recharge", amount = 399.0, name = "Jio Recharge")
        assertDebit(phonepe, "Paid ₹2,499 to Flipkart", amount = 2499.0, name = "Flipkart")
        assertDebit(phonepe, "₹50 paid to Tea Stall", amount = 50.0, name = "Tea Stall")
        assertDebit(paytm, "Paid ₹1,000 to Paytm Mall", amount = 1000.0, name = "Paytm Mall")
        assertDebit(paytm, "₹250 sent to Suresh", amount = 250.0, name = "Suresh")
        assertDebit(cred, "Payment successful", "You paid ₹12,500 towards HDFC Credit Card bill", amount = 12500.0)
        assertDebit(bhim, "Debit alert", "Rs 800 debited from your account for UPI/paytmqr", amount = 800.0)
        assertDebit(whatsapp, "Payment sent", "You paid ₹320 to Kirana Store", amount = 320.0, name = "Kirana Store")
        assertDebit(gpay, "Rs 2,000/- paid to Landlord", amount = 2000.0, name = "Landlord")
    }

    // ── UPI / bank credits ─────────────────────────────────────────────────────────────────

    @Test fun upi_and_bank_credits() {
        assertCredit(gpay, "You received ₹2,000 from Rohan Sharma", amount = 2000.0, name = "Rohan Sharma")
        assertCredit(gpay, "₹500 received from Priya", amount = 500.0, name = "Priya")
        assertCredit(gpay, "You received ₹10,000 from EMPLOYER PVT LTD", amount = 10000.0, name = "EMPLOYER PVT LTD")
        assertCredit(phonepe, "You've received ₹750 from Anil", amount = 750.0, name = "Anil")
        assertCredit(paytm, "You've received ₹500 from Priya in your wallet", amount = 500.0, name = "Priya")
        assertCredit(paytm, "Rs 600 added to your Paytm Wallet", amount = 600.0)
        assertCredit(bhim, "Credit alert", "You have received Rs 1,500 in your account", amount = 1500.0)
        assertCredit(hdfc, "Rs.50,000.00 credited to a/c XX1234 on 01-06 - Salary", amount = 50000.0)
        assertCredit(sbi, "Credit", "Your a/c XX4567 credited by Rs 1,200 via IMPS from RAHUL", amount = 1200.0)
        assertCredit(icici, "INR 2,000 credited to your account XX1234 by NEFT", amount = 2000.0)
        assertCredit(hdfc, "Refund", "Rs 450 refunded to your a/c", amount = 450.0)
        assertCredit(icici, "Credit", "1,500.00 INR credited to your account", amount = 1500.0)
    }

    // ── Bank debit alerts (UPI / card / NEFT), with balances that must be ignored ───────────

    @Test fun bank_debit_alerts() {
        assertDebit(hdfc, "Txn alert", "Rs.500.00 debited from a/c XX1234 to VPA swiggy@ybl. Avl bal Rs.10,000", amount = 500.0)
        assertDebit(sbi, "Alert", "Dear Customer, Rs.99 debited by SBI for UPI/Zomato Ref 123. Avl Bal Rs.5000", amount = 99.0)
        assertDebit(icici, "Transaction Alert", "Acct XX1234 debited with Rs 750.00 on 12-06; UPI", amount = 750.0)
        assertDebit(axis, "Axis Bank", "INR 1,234.00 debited from A/c no. XX5678 on 10-06-26", amount = 1234.0)
        assertDebit(kotak, "Spend alert", "Rs 2,000 spent on your Kotak Debit Card at SWIGGY on 11-06", amount = 2000.0, name = "SWIGGY")
        assertDebit(hdfc, "Alert", "Your A/c XX9999 is debited for Rs. 350.50 towards electricity bill", amount = 350.50)
        assertDebit(icici, "Card spend", "Rs 5,499 spent on your HDFC Credit Card at AMAZON INDIA on 12-06-26", amount = 5499.0, name = "AMAZON INDIA")
        assertDebit(axis, "Card", "INR 899.00 spent on Axis Bank Credit Card at NETFLIX.COM", amount = 899.0, name = "NETFLIX.COM")
        assertDebit(kotak, "Card", "Rs.1,250 charged to your card ending 1234 at UBER", amount = 1250.0, name = "UBER")
        assertDebit(sbi, "Withdrawal", "Rs 3,000 withdrawn from ATM at MG Road on 09-06", amount = 3000.0)
    }

    // ── Commerce app order/payment confirmations (debit, merchant from package) ──────────────

    @Test fun commerce_orders_are_debits() {
        assertDebit("com.application.zomato", "Order confirmed", "Your order has been placed for Rs 428.", amount = 428.0, name = "Zomato")
        assertDebit("in.swiggy.android", "Payment successful", "You paid ₹530 for your Swiggy order.", amount = 530.0, name = "Swiggy")
        assertDebit("com.grofers.customerapp", "Payment successful", "Paid Rs 612 for your Blinkit order.", amount = 612.0, name = "Blinkit")
        assertDebit("com.zeptoconsumerapp", "Order placed", "Your order has been placed for Rs 247.", amount = 247.0, name = "Zepto")
        assertDebit("com.bigbasket.mobileapp", "Order confirmed", "Order total Rs 1,899. Payment successful.", amount = 1899.0, name = "BigBasket")
        assertDebit("com.flipkart.android", "Order confirmed", "Payment received by Flipkart. Order total ₹2,059.", amount = 2059.0, name = "Flipkart")
        assertDebit("in.amazon.mShop.android.shopping", "Order placed", "Your order is confirmed. Order total ₹1,299. Payment successful.", amount = 1299.0, name = "Amazon")
        assertDebit("com.ubercab", "UberRide", "You paid ₹132 for your trip.", amount = 132.0, name = "Uber")
        assertDebit("com.olacabs.customer", "Ride completed", "Total fare Rs 245 paid.", amount = 245.0, name = "Ola")
        assertDebit("com.rapido.passenger", "Ride completed", "You paid ₹78 for your ride.", amount = 78.0, name = "Rapido")
        assertDebit("com.bt.bms", "Booking confirmed", "Booking confirmed. Order total Rs 500.", amount = 500.0, name = "BookMyShow")
        assertDebit("com.Dominos", "Order confirmed", "Payment successful. Order total Rs 649.", amount = 649.0, name = "Domino's")
    }

    // ── OTP / verification: always discarded ────────────────────────────────────────────────

    @Test fun otp_messages_discarded() {
        assertOtp(hdfc, "123456 is your OTP for transaction of Rs 5000. Do not share.")
        assertOtp(gpay, "Your one-time password is 8842")
        assertOtp(phonepe, "Use OTP 4567 to authorise payment of ₹2,000")
        assertOtp(icici, "5567 is your verification code")
        assertOtp("com.amazon", "OTP for your Amazon order is 9931")
        assertOtp(axis, "Your Axis Bank net banking password reset code is 4821")
        assertOtp(sbi, "Enter OTP 2210 to complete your payment of Rs 1,500")
    }

    // ── A real debit alert that merely WARNS about OTP must still be captured ────────────────

    @Test fun debit_alert_with_otp_safety_footer_is_still_captured() {
        assertDebit(
            hdfc, "Spend alert",
            "Rs 1,499 debited from a/c XX1234 at FLIPKART. Never share your OTP/CVV with anyone.",
            amount = 1499.0,
        )
    }

    // ── Promotions: never auto-captured (routed to review at most) ───────────────────────────

    @Test fun promotions_are_not_captured() {
        assertRejected(gpay, "Get up to 50% cashback this weekend!")
        assertRejected(phonepe, "Win ₹1000 cashback on your next bill payment")
        assertRejected("in.swiggy.android", "Flat ₹150 off on Swiggy orders above ₹299")
        assertRejected(paytm, "₹500 cashback unlocked! Redeem now")
        assertRejected(hdfc, "Pre-approved personal loan of Rs 5,00,000. Apply now")
        assertRejected(gpay, "You could earn ₹200 by referring a friend")
        assertRejected(phonepe, "Scratch card worth ₹50 won on your payment")
        assertRejected("com.zeptoconsumerapp", "Snacks starting at ₹49")
        assertRejected("com.application.zomato", "Buy 1 Get 1 free. Order now and save ₹300")
        assertRejected(icici, "Congratulations! You are eligible for a credit card offer")
        assertRejected(paytm, "Recharge now and get ₹30 cashback instantly")
        assertRejected(hdfc, "No cost EMI offer on purchases above ₹3,000")
    }

    // ── Balance pings / failed / pending / requests / tracking: not transactions ────────────

    @Test fun non_transactions_are_not_captured() {
        assertRejected(hdfc, "Your account balance is Rs 5,400")
        assertRejected(sbi, "Available balance in a/c XX1234 is Rs 23,000")
        assertRejected("com.application.zomato", "Payment failed", "Payment of Rs 428 failed. Please try again.")
        assertRejected("in.swiggy.android", "Complete payment", "Complete payment of Rs 530 to place your order.")
        assertRejected("com.application.zomato", "Preparing your order", "Arriving in 17 minutes. Bill total Rs 428.")
        assertRejected("com.ubercab", "Payment request", "Pay now ₹132 to complete your trip payment.")
        assertRejected("com.application.zomato", "Order placed", "Your order has been placed for Rs 9999999.")
        assertRejected(phonepe, "Reminder", "You have a pending payment request of ₹600 from Aman")
        assertRejected(gpay, "Mandate", "Your autopay mandate of ₹199 will be debited tomorrow")
    }

    // ── Upcoming / scheduled autopay reminders: NOT a completed payment (real-world misses) ──

    @Test fun upcoming_autopay_reminders_are_not_captured() {
        assertRejected(
            gpay, "Upcoming Autopay payment to Google Play",
            "Autopay payment of ₹130.00 to Google Play is scheduled for Jun 22, 2026. " +
                "Make sure to have sufficient balance in your bank account. Tap to view details.",
        )
        assertRejected(
            phonepe, "Upcoming payment",
            "Your Netflix autopay of ₹649 is scheduled for tomorrow. Ensure sufficient balance.",
        )
        assertRejected(
            gpay, "Autopay reminder",
            "An upcoming autopay payment of ₹199 to Spotify is scheduled on 25 Jun 2026.",
        )
    }
}
