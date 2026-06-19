package com.moneytracker.parser

import com.moneytracker.data.entity.Direction

/**
 * Regex-based parser that turns a payment/bank notification (title + text) into a
 * [ParseResult]. It is pure Kotlin (no Android dependencies) so it is fully unit-testable on
 * the JVM — see TransactionParserTest.
 *
 * Order of operations is deliberate:
 *   1. OTP guard FIRST — anything that looks like a one-time password is discarded and never
 *      reaches amount extraction or storage.
 *   2. Amount — no rupee amount ⇒ not a transaction ⇒ Unparsed.
 *   3. Direction — debit vs credit from verb cues; ambiguous/none ⇒ Unparsed.
 *   4. Counterparty + account hint — best-effort; missing counterparty falls back to "Unknown".
 *
 * REAL EXAMPLE NOTIFICATION TEXTS (also encoded as unit tests):
 *   Google Pay : "₹450 paid to Swiggy"                              -> DEBIT,  Swiggy
 *   Google Pay : "You paid ₹1,250 to BigBasket"                     -> DEBIT,  BigBasket
 *   Google Pay : "You received ₹2,000 from Rohan Sharma"            -> CREDIT, Rohan Sharma
 *   PhonePe    : "Payment of ₹1,200 to AMAZON PAY successful"       -> DEBIT,  AMAZON PAY
 *   PhonePe    : "₹399 paid to Jio Recharge"                        -> DEBIT,  Jio Recharge
 *   Paytm      : "You've received ₹500 from Priya in your wallet"   -> CREDIT, Priya
 *   ICICI      : "Acct XX1234 debited with Rs 750.00 on 12-06; UPI" -> DEBIT,  (acct XX1234)
 *   HDFC       : "Rs.2,300.00 credited to A/c XX9988 from NEFT"     -> CREDIT, (A/c XX9988)
 *   SBI        : "Your a/c XX4567 is debited by Rs 99 for UPI/Zomato"-> DEBIT, Zomato
 *
 * OTP EXAMPLES (must be discarded, never stored):
 *   "123456 is your OTP for transaction of Rs 5000. Do not share."
 *   "Your one-time password is 8842"
 *   "Use OTP 4567 to authorise payment of ₹2,000"
 */
object TransactionParser {

    private const val MAX_AUTO_TRANSACTION_AMOUNT = 500_000.0

    fun parse(
        @Suppress("UNUSED_PARAMETER") packageName: String,
        title: String,
        text: String,
    ): ParseResult {
        val combined = listOf(title, text).filter { it.isNotBlank() }.joinToString(". ")
        if (combined.isBlank()) return ParseResult.Unparsed("empty notification")

        // 1) OTP / verification messages are discarded outright.
        if (looksLikeOtp(combined)) return ParseResult.Otp

        // 2) Amount is mandatory for a transaction.
        val amount = extractAmount(combined)
            ?: return ParseResult.Unparsed("no rupee amount found")
        if (!isSaneAmount(amount)) return ParseResult.Unparsed("amount outside safe auto-capture range")
        if (isBlockedCommerceNotification(packageName, combined)) {
            return ParseResult.Unparsed("commerce notification needs review")
        }

        // 3) Direction.
        val direction = extractCommerceDirection(packageName, combined, amount)
            ?: extractDirection(combined)
            ?: return ParseResult.Unparsed("direction (debit/credit) not recognized")

        // 4) Counterparty + account hint (best effort).
        val counterparty = extractCounterparty(combined, direction) ?: merchantForPackage(packageName) ?: "Unknown"
        val accountHint = extractAccountHint(combined)

        return ParseResult.Parsed(
            ParsedTransaction(
                amount = amount,
                direction = direction,
                counterparty = counterparty,
                accountHint = accountHint,
            )
        )
    }

    // ── OTP detection ─────────────────────────────────────────────────────────────────────

    private val otpKeyword = Regex(
        """\b(otp|one[\s-]?time[\s-]?password|verification code|secure code|security code|do not share)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** "123456 is your code" / "use code 4567" style, even without the literal word "OTP". */
    private val otpCodeContext = Regex(
        """\b\d{4,8}\b[^.]{0,30}\bcode\b|\bcode\b[^.]{0,15}\b\d{4,8}\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun looksLikeOtp(text: String): Boolean =
        otpKeyword.containsMatchIn(text) || otpCodeContext.containsMatchIn(text)

    // ── Amount ────────────────────────────────────────────────────────────────────────────

    // Rupee symbol / mojibake rupee / Rs / Rs. / INR followed by an Indian-formatted number.
    private val amountRegex = Regex(
        """(?:₹|â‚¹|rs\.?|inr)\s?([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractAmount(text: String): Double? {
        val raw = amountRegex.find(text)?.groupValues?.get(1) ?: return null
        return raw.replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    private fun isSaneAmount(amount: Double): Boolean =
        amount > 0.0 && amount <= MAX_AUTO_TRANSACTION_AMOUNT

    // ── Direction ─────────────────────────────────────────────────────────────────────────

    private val creditRegex = Regex(
        """\b(received|credited|refund(?:ed)?|added to|deposit(?:ed)?|cr\.?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val debitRegex = Regex(
        """\b(paid|sent|debited|debit|payment|spent|withdrawn|purchase[d]?|dr\.?)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractDirection(text: String): Direction? = when {
        // "credited", "received" are unambiguous credit cues; check them first.
        creditRegex.containsMatchIn(text) && !isDebitDominant(text) -> Direction.CREDIT
        debitRegex.containsMatchIn(text) -> Direction.DEBIT
        creditRegex.containsMatchIn(text) -> Direction.CREDIT
        else -> null
    }

    private val commercePositiveEvidenceRegex = Regex(
        """\b(order placed|order has been placed|order successfully placed|order confirmed|order successful|booking confirmed|ticket booked|trip completed|ride completed|payment successful|payment completed|payment received by|paid successfully|you paid|paid rs|paid inr|paid ₹|paid â‚¹|charged rs|charged inr|charged ₹|charged â‚¹|purchase confirmed|purchase successful|total fare|fare paid|grand total|order total|invoice generated|bill paid)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val commerceNegativeEvidenceRegex = Regex(
        """\b(refund|refunded|cashback|coupon|promo|offer|discount|save|deal|starting at|starts at|from rs|from inr|from ₹|from â‚¹|under rs|under inr|under ₹|under â‚¹|up to|upto|cancelled|canceled|failed|declined|reversed|wallet balance|balance|cod|cash on delivery|pay on delivery|pay later|payment pending|complete payment|awaiting payment|pay now|retry payment|payment request|prepaid balance)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val trackingOnlyCommerceRegex = Regex(
        """\b(preparing your order|on the way|arriving in|out for delivery|delivery partner|will be delivered|has been shipped|shipped|packed|picked up|driver assigned|captain assigned|ride arriving|reached pickup|reached destination)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun isBlockedCommerceNotification(packageName: String, text: String): Boolean =
        merchantForPackage(packageName) != null &&
            (commerceNegativeEvidenceRegex.containsMatchIn(text) ||
                (trackingOnlyCommerceRegex.containsMatchIn(text) && !commercePositiveEvidenceRegex.containsMatchIn(text)))

    private fun extractCommerceDirection(packageName: String, text: String, amount: Double): Direction? =
        if (
            merchantForPackage(packageName) != null &&
            isSaneAmount(amount) &&
            commercePositiveEvidenceRegex.containsMatchIn(text) &&
            !commerceNegativeEvidenceRegex.containsMatchIn(text)
        ) {
            Direction.DEBIT
        } else {
            null
        }

    /**
     * Guards the rare case where both cues appear (e.g. "payment received"): if a strong debit
     * verb like "debited"/"paid to" is present we treat it as debit.
     */
    private fun isDebitDominant(text: String): Boolean =
        Regex("""\b(debited|paid to|payment of|spent)\b""", RegexOption.IGNORE_CASE)
            .containsMatchIn(text)

    // ── Counterparty (merchant / payer) ───────────────────────────────────────────────────

    // Words that signal the end of a name when scanning after "to"/"from".
    private const val STOP =
        """(?:is|was|on|via|using|successful(?:ly)?|ref|reference|upi|a/c|ac|acct|account|""" +
            """your|with|at|dated|for|in|txn|transaction|wallet|bank|vpa|id)"""

    private val debitNameRegex = Regex(
        """(?:paid to|sent to|transferred to|payment of [^ ]+ to|to)\s+(.+?)""" +
            """(?:\s+$STOP\b|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val creditNameRegex = Regex(
        """(?:received[^.]*?from|credited by|from)\s+(.+?)""" +
            """(?:\s+$STOP\b|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )

    // "UPI/Zomato" or "UPI-Swiggy" style merchant tail used by some bank notifications.
    private val upiMerchantRegex = Regex(
        """\bupi[/\-]([a-z0-9][a-z0-9 ._&'-]*?)(?:[/\-]|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractCounterparty(text: String, direction: Direction): String? {
        val regex = if (direction == Direction.CREDIT) creditNameRegex else debitNameRegex
        cleanName(regex.find(text)?.groupValues?.get(1))?.let { return it }
        // Bank-style "UPI/Merchant" fallback (common for debit alerts).
        cleanName(upiMerchantRegex.find(text)?.groupValues?.get(1))?.let { return it }
        return null
    }

    private fun cleanName(raw: String?): String? {
        val name = raw?.trim()
            ?.trim('.', ',', '!', ';', ':', '-', '"', '\'')
            ?.trim()
            ?: return null
        // Reject empties and pure-number/garbage captures.
        if (name.isBlank()) return null
        if (!name.any { it.isLetter() }) return null
        return name
    }

    // ── Account hint ──────────────────────────────────────────────────────────────────────

    // "A/c XX1234", "Acct no. XXXX1234", "account XX9988", etc.
    private val accountRegex = Regex(
        """(?:a/c|ac|acct|account)\.?\s*(?:no\.?|number)?\s*([xX*]{1,}\d{2,}|\d{4,})""",
        RegexOption.IGNORE_CASE,
    )
    private val bankNameRegex = Regex(
        """\b([A-Z][A-Za-z]+ Bank)\b""",
    )

    private fun extractAccountHint(text: String): String? {
        accountRegex.find(text)?.groupValues?.get(1)?.let { return "A/c $it" }
        bankNameRegex.find(text)?.groupValues?.get(1)?.let { return it }
        return null
    }

    private fun merchantForPackage(packageName: String): String? = packageMerchants[packageName]

    private val packageMerchants = mapOf(
        "com.application.zomato" to "Zomato",
        "in.swiggy.android" to "Swiggy",
        "com.grofers.customerapp" to "Blinkit",
        "com.zeptoconsumerapp" to "Zepto",
        "com.bigbasket.mobileapp" to "BigBasket",
        "com.dunzo.user" to "Dunzo",
        "com.licious" to "Licious",
        "com.milkbasket.app" to "MilkBasket",
        "app.countrydelight.in.countrydelight" to "Country Delight",
        "in.dmart" to "DMart Ready",
        "com.urbanclap.urbanclap" to "Urban Company",
        "in.amazon.mShop.android.shopping" to "Amazon",
        "com.flipkart.android" to "Flipkart",
        "com.myntra.android" to "Myntra",
        "com.ril.ajio" to "AJIO",
        "com.fsn.nykaa" to "Nykaa",
        "com.meesho.supply" to "Meesho",
        "com.tatadigital.tcp" to "Tata Neu",
        "com.jpl.jiomart" to "JioMart",
        "com.croma.app" to "Croma",
        "com.magicpin.local" to "Magicpin",
        "com.ubercab" to "Uber",
        "com.olacabs.customer" to "Ola",
        "com.rapido.passenger" to "Rapido",
        "com.theporter.android.customerapp" to "Porter",
        "in.juspay.nammayatri" to "Namma Yatri",
        "com.blusmart.rider" to "BluSmart",
        "com.makemytrip" to "MakeMyTrip",
        "com.goibibo" to "Goibibo",
        "com.easemytrip.android" to "EaseMyTrip",
        "com.cleartrip.android" to "Cleartrip",
        "com.ixigo" to "ixigo",
        "com.irctc.air" to "IRCTC",
        "in.redbus.android" to "redBus",
        "com.bt.bms" to "BookMyShow",
        "com.faasoos.mobile" to "EatSure / Faasos",
        "com.Dominos" to "Domino's",
        "com.yum.kfc" to "KFC",
        "com.netflix.mediaclient" to "Netflix",
        "com.spotify.music" to "Spotify",
        "com.apollo.patientapp" to "Apollo 24/7",
        "com.phonegap.rxpal" to "PharmEasy",
        "com.aranoah.healthkart.plus" to "Tata 1mg",
        "com.NetmedsMarketplace.Netmeds" to "Netmeds",
        "com.practo.fabric" to "Practo",
        "com.mobikwik_new" to "MobiKwik",
        "com.freecharge.android" to "Freecharge",
    )
}
