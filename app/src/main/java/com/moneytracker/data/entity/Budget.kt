package com.moneytracker.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A monthly spending limit for a category (on-device only). */
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey
    val categoryId: Long,

    /** Monthly limit in rupees. */
    val monthlyLimit: Double,
)
