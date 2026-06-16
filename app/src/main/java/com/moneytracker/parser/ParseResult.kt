package com.moneytracker.parser

import com.moneytracker.data.entity.Direction

/** The extracted fields of a recognized financial notification (UI/Room-agnostic). */
data class ParsedTransaction(
    val amount: Double,
    val direction: Direction,
    /** Merchant (debit) or payer (credit). "Unknown" when the template couldn't isolate it. */
    val counterparty: String,
    /** e.g. "A/c XX1234" or "HDFC Bank", when present in the text. */
    val accountHint: String?,
)

/**
 * Outcome of running [TransactionParser] over one notification.
 *
 * - [Parsed]   → a real transaction to store in the `transactions` table.
 * - [Otp]      → a one-time-password / verification message: DISCARD, never store.
 * - [Unparsed] → looks like it could matter but no template matched: keep in
 *                `unparsed_notifications` for user review and future parser work.
 */
sealed interface ParseResult {
    data class Parsed(val transaction: ParsedTransaction) : ParseResult
    data object Otp : ParseResult
    data class Unparsed(val reason: String) : ParseResult
}
