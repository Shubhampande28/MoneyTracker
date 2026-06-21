package com.moneytracker.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A captured notification from a monitored app that the parser could NOT confidently turn
 * into a [TransactionEntity]. We never silently drop financial-looking notifications; they
 * land here so the user can review/categorize them on the Review screen, and so we can study
 * real-world text to add new parser patterns later.
 *
 * NOTE: notifications detected as OTP / one-time-password are discarded entirely and are
 * NEVER written to this table (see TransactionParser).
 */
@Entity(tableName = "unparsed_notifications")
data class UnparsedNotification(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "source_app")
    val sourceApp: String,

    /** Combined title + text of the original notification. */
    @ColumnInfo(name = "raw_text")
    val rawText: String,

    val timestamp: Long,

    /** True once the user has reviewed/dismissed it; hidden from the Review list. */
    val dismissed: Boolean = false,

    /**
     * The system notification key (StatusBarNotification.key) this row was captured from, if any.
     * Used to dedupe when the listener replays still-posted notifications on reconnect/backfill.
     */
    @ColumnInfo(name = "notification_key")
    val notificationKey: String? = null,
)
