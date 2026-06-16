package com.moneytracker.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Auto-categorization memory: "whenever a transaction's counterparty equals [merchant], assign
 * [categoryId]". Created/updated when the user manually categorizes a transaction, then applied
 * automatically to future captures and existing same-merchant transactions.
 */
@Entity(tableName = "merchant_rules")
data class MerchantRule(
    @PrimaryKey
    val merchant: String,

    val categoryId: Long,
)
