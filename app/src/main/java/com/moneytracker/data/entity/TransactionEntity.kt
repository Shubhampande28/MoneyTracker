package com.moneytracker.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Direction of money movement relative to the user. */
enum class Direction { DEBIT, CREDIT }

/**
 * A successfully parsed financial transaction extracted from a payment-app notification.
 *
 * [rawNotificationText] is retained so a transaction can be re-parsed later if/when we
 * improve the parser, and for user-facing debugging on the Review screen.
 */
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Amount in rupees (e.g. 450.00). Always positive; sign is conveyed by [direction]. */
    val amount: Double,

    val direction: Direction,

    /** Merchant (for debit) or payee/sender (for credit). May be empty if unknown. */
    @ColumnInfo(name = "counterparty")
    val counterparty: String,

    /** User-assignable category id (FK to categories.id). Null until the user assigns one. */
    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,

    /** Source app package name, e.g. com.phonepe.app. */
    @ColumnInfo(name = "source_app")
    val sourceApp: String,

    /** Account hint if present in the text, e.g. "A/c XX1234" or "HDFC Bank". Nullable. */
    @ColumnInfo(name = "account_hint")
    val accountHint: String? = null,

    /** Notification post time, epoch millis. */
    val timestamp: Long,

    /** Full original notification text, kept for re-parsing/debugging. */
    @ColumnInfo(name = "raw_notification_text")
    val rawNotificationText: String,

    /** Optional free-text note the user can attach when editing a transaction. */
    @ColumnInfo(name = "note")
    val note: String? = null,

    /**
     * The system notification key (StatusBarNotification.key) this row was captured from, if any.
     * Used to dedupe when the listener replays still-posted notifications on reconnect/backfill.
     */
    @ColumnInfo(name = "notification_key")
    val notificationKey: String? = null,
)
