package com.moneytracker.parser

import com.moneytracker.data.entity.Direction
import kotlin.math.abs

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
        if (looksLikePromotionalNotification(combined)) {
            return ParseResult.Unparsed("promotional notification needs review")
        }
        if (looksLikeRequestOrPending(combined)) {
            return ParseResult.Unparsed("payment request / pending / scheduled — not a completed transaction")
        }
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
    //
    // We must catch OTP/verification messages, but NOT discard a real debit/credit alert just
    // because it appends a safety footer like "Never share your OTP/CVV". So we only treat a
    // message as OTP when an OTP word appears in an *issuance* context (delivering a code), or a
    // spelled-out one-time-password / PIN phrase is present, or a bare code sits next to "code".

    /** Spelled-out one-time-password / PIN / verification phrases — unambiguous issuance. */
    private val otpStrong = Regex(
        """\b(?:one[\s-]?time[\s-]?password|verification code|verification pin|security code|secure code|""" +
            """passcode|pass code|m-?pin|t-?pin|i-?pin|authentication code|auth code|login code|access code)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** "OTP" only when it is being delivered/requested, e.g. "is your OTP", "OTP is", "use OTP". */
    private val otpPhrase = Regex(
        """\b(?:is your otp|otp is|otp\s*[:\-]|otp for|use otp|enter otp|your otp is|otp to (?:complete|verify|authorise|authorize)|one[\s-]?time[\s-]?password is)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** "123456 ... code" / "code ... 4567" style, even without the literal word "OTP". */
    private val otpCodeContext = Regex(
        """\b\d{4,8}\b[^.]{0,30}\bcode\b|\bcode\b[^.]{0,15}\b\d{4,8}\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun looksLikeOtp(text: String): Boolean =
        otpStrong.containsMatchIn(text) || otpPhrase.containsMatchIn(text) || otpCodeContext.containsMatchIn(text)

    // ── Amount ────────────────────────────────────────────────────────────────────────────

    // Currency BEFORE the number: ₹ / mojibake ₹ / Rs / Rs. / INR, then an Indian-formatted
    // number, with an optional K / L / lakh shorthand suffix (e.g. "₹1.2K", "Rs 2L").
    private val amountPrefixRegex = Regex(
        """(?:₹|â‚¹|rs\.?|inr)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)(?:\s?(k|l|lakh|lac)\b)?""",
        RegexOption.IGNORE_CASE,
    )

    // Currency AFTER the number: "1,234.00 INR", "1234 Rs." — some banks/cards phrase it this way.
    private val amountSuffixRegex = Regex(
        """\b([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s?(?:inr|rs\.?)\b""",
        RegexOption.IGNORE_CASE,
    )

    // A figure is an account balance / limit (not the transacted amount) when the text right
    // before it ends in one of these cues.
    private val balanceContextRegex = Regex(
        """\b(?:bal|balance|avl|avbl|available|avail\.?\s*bal|avbl\.?\s*bal|a/c bal|""" +
            """limit|wallet bal|outstanding|o/s|closing|ledger)\b[^0-9₹]{0,14}$""",
        RegexOption.IGNORE_CASE,
    )

    // Verbs that sit next to the real transacted amount; used to disambiguate when a message
    // contains several rupee figures (e.g. amount + balance + cashback).
    private val amountVerbRegex = Regex(
        """\b(paid|sent|debited|debit|spent|withdrawn|purchase|received|credited|refund|deposited|charged|deducted|transferred)\b""",
        RegexOption.IGNORE_CASE,
    )

    private data class AmountMatch(val value: Double, val start: Int)

    private fun extractAmount(text: String): Double? {
        val prefixMatches = amountPrefixRegex.findAll(text).mapNotNull { m ->
            val number = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            val multiplier = when (m.groupValues[2].lowercase()) {
                "k" -> 1_000.0
                "l", "lakh", "lac" -> 100_000.0
                else -> 1.0
            }
            val value = number * multiplier
            if (value <= 0.0) null else AmountMatch(value, m.range.first)
        }.toList()
        // Number-then-currency, only kept when it does not overlap a prefix match already found.
        val suffixMatches = amountSuffixRegex.findAll(text).mapNotNull { m ->
            val value = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            if (value <= 0.0) return@mapNotNull null
            if (prefixMatches.any { m.range.first in (it.start - 2)..(it.start + 24) }) null
            else AmountMatch(value, m.range.first)
        }.toList()
        val matches = (prefixMatches + suffixMatches).sortedBy { it.start }
        if (matches.isEmpty()) return null

        // Prefer figures that are NOT preceded by a balance/limit cue; fall back to all if every
        // figure looks like a balance (direction detection still gates non-transactions).
        val transactional = matches.filterNot { balanceContextRegex.containsMatchIn(text.substring(0, it.start)) }
        val candidates = transactional.ifEmpty { matches }

        // With multiple candidates, pick the one closest to a debit/credit verb; otherwise the first.
        val verbPositions = amountVerbRegex.findAll(text).map { it.range.first }.toList()
        return if (candidates.size == 1 || verbPositions.isEmpty()) {
            candidates.first().value
        } else {
            candidates.minByOrNull { c -> verbPositions.minOf { abs(it - c.start) } }!!.value
        }
    }

    private fun isSaneAmount(amount: Double): Boolean =
        amount > 0.0 && amount <= MAX_AUTO_TRANSACTION_AMOUNT

    private val promotionalRegex = Regex(
        """\b(""" +
            // Ad / offer vocabulary.
            """sponsored|advertisement|ad\b|cashback|cash back|coupon|promo|promocode|promo code|""" +
            """voucher|offer|discount|deal|sale|save|reward|scratch card|loyalty|""" +
            // Calls to action / urgency.
            """congrats|congratulations|claim|redeem|spin|referral|invite|bonus|assured|""" +
            """guaranteed|lucky|jackpot|exciting|hurry|expires|expiring|last day|""" +
            """limited time|limited period|lowest price|best price|buy now|shop now|order now|""" +
            """unlock|introducing|don'?t miss|""" +
            // Percentage / "from / up to" pricing patterns.
            """\d+%\s*(?:off|cashback|discount)|flat\s+\d+|up to|upto|starting at|starts at|@ ?just|""" +
            // Money-bait verbs combined with currency.
            """get\s+(?:rs\.?|inr|₹|â‚¹|Ã¢â€šÂ¹)|earn\s+(?:rs\.?|inr|₹|â‚¹|Ã¢â€šÂ¹)|win\s+(?:up\s+to|rs\.?|inr|₹)|win\b|""" +
            // Lending / card marketing (note: real "EMI debited" is NOT matched here).
            """pre-?\s?approved|eligible for|apply now|instant loan|personal loan|loan offer|""" +
            """credit card offer|no cost emi|emi offer|interest rate""" +
            """)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun looksLikePromotionalNotification(text: String): Boolean =
        promotionalRegex.containsMatchIn(text)

    // Money that hasn't actually moved yet: collect/pay requests, pending payments, and future
    // scheduled/autopay debits. "mandate" alone is NOT here — an executed autopay debit is real;
    // only the upcoming/setup phrasings ("mandate of", "will be debited") are rejected.
    private val requestOrPendingRegex = Regex(
        """\b(payment request|requesting|is requesting|requested (?:rs|inr|₹|money)|collect request|""" +
            """pending payment|payment pending|payment is pending|""" +
            """will be (?:debited|deducted|charged)|to be debited|""" +
            """due tomorrow|due on|is due|""" +
            // Upcoming / scheduled autopay reminders (e.g. Google Play, Netflix autopay notices).
            """upcoming|scheduled for|scheduled on|is scheduled|scheduled payment|""" +
            """auto-?pay payment|autopay mandate|mandate of|set up (?:a )?mandate|""" +
            """sufficient balance)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun looksLikeRequestOrPending(text: String): Boolean =
        requestOrPendingRegex.containsMatchIn(text)

    // ── Direction ─────────────────────────────────────────────────────────────────────────

    private val creditRegex = Regex(
        """\b(received|credited|refund(?:ed)?|reversed|reversal|added to|deposit(?:ed)?|cr\.?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val debitRegex = Regex(
        """\b(paid|sent|debited|debit|payment|spent|withdrawn|purchase[d]?|deducted|deduct|charged|transferred|dr\.?)\b""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Decide debit vs credit. "Dominant" phrases (e.g. "credited", "paid to", "to your account")
     * resolve the common case where both a debit and a credit word appear in the same message.
     */
    private fun extractDirection(text: String): Direction? {
        val creditDominant = isCreditDominant(text)
        val debitDominant = isDebitDominant(text)
        if (creditDominant && !debitDominant) return Direction.CREDIT
        if (debitDominant && !creditDominant) return Direction.DEBIT
        if (creditDominant && debitDominant) return Direction.DEBIT // own debit alert that names a credit

        // Neither phrase is dominant — fall back to plain verb presence.
        val hasCredit = creditRegex.containsMatchIn(text)
        val hasDebit = debitRegex.containsMatchIn(text)
        return when {
            hasDebit && !hasCredit -> Direction.DEBIT
            hasCredit && !hasDebit -> Direction.CREDIT
            hasDebit && hasCredit -> Direction.CREDIT // e.g. "payment received"
            else -> null
        }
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

    // Strong "money left the account" phrases. Note the negative lookahead: "paid/sent/
    // transferred to your account" is an INBOUND credit, so we don't let "... to" match "your".
    private val debitDominantRegex = Regex(
        """\b(?:debited|deducted|withdrawn|spent|purchase[d]?|charged|payment of)\b""" +
            """|\b(?:paid|sent|transferred) to (?!your\b)""",
        RegexOption.IGNORE_CASE,
    )

    // Strong "money entered the account" phrases (incl. "... to your account/wallet/card").
    private val creditDominantRegex = Regex(
        """\b(?:credited|deposited|received from|received in|refund(?:ed)?|reversed|added to your)\b""" +
            """|\bto your (?:account|a/c|ac|bank|wallet|card)\b|\bin your (?:account|a/c|ac|wallet)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun isDebitDominant(text: String): Boolean = debitDominantRegex.containsMatchIn(text)
    private fun isCreditDominant(text: String): Boolean = creditDominantRegex.containsMatchIn(text)

    // ── Counterparty (merchant / payer) ───────────────────────────────────────────────────

    // Words that signal the end of a name when scanning after "to"/"from".
    private const val STOP =
        """(?:is|was|on|via|using|successful(?:ly)?|ref|reference|rrn|utr|info|ending|""" +
            """upi|a/c|ac|acct|account|your|with|at|dated|for|in|txn|transaction|""" +
            """wallet|bank|vpa|id|no|number|towards|trf)"""

    private val debitNameRegex = Regex(
        // (?!your\b) so "charged to your card" / "to your account" isn't taken as a payee name.
        """(?:paid to|sent to|transferred to|trf to|payment of [^ ]+ to|towards|to)\s+(?!your\b)(.+?)""" +
            """(?:\s+$STOP\b|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )
    private val creditNameRegex = Regex(
        """(?:received[^.]*?from|credited by|credit from|from)\s+(.+?)""" +
            """(?:\s+$STOP\b|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )

    // Card spends: "spent ... at AMAZON INDIA on 2026-06-12" → AMAZON INDIA. The merchant must
    // start with a capital so we don't grab "at 10:30" / "at the".
    private val debitAtMerchantRegex = Regex(
        // A '.' only ends the name when it's a sentence period (followed by space/end), so domain
        // merchants like "NETFLIX.COM" stay intact while "... at STARBUCKS." trims the period.
        """\bat\s+([A-Z][A-Za-z0-9 &._'\-]{2,}?)(?:\s+$STOP\b|[,!;\n]|\.(?=\s|$)|$)""",
    )

    // "UPI/Zomato" or "UPI-Swiggy" style merchant tail used by some bank notifications.
    private val upiMerchantRegex = Regex(
        """\bupi[/\-]([a-z0-9][a-z0-9 ._&'-]*?)(?:[/\-]|[.,!;\n]|$)""",
        RegexOption.IGNORE_CASE,
    )

    private fun extractCounterparty(text: String, direction: Direction): String? {
        val regex = if (direction == Direction.CREDIT) creditNameRegex else debitNameRegex
        cleanName(regex.find(text)?.groupValues?.get(1))?.let { return it }
        if (direction == Direction.DEBIT) {
            // Card-style "spent at MERCHANT" fallback.
            cleanName(debitAtMerchantRegex.find(text)?.groupValues?.get(1))?.let { return it }
        }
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
