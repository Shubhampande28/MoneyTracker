package com.moneytracker.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A spending category the user can assign to a transaction. Seeded with sensible defaults. */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    /** Emoji used as the category icon in the UI. */
    val icon: String,

    /** ARGB accent color for the category (used for chips, donut slices, etc.). */
    val color: Long = 0xFF8A7CFF,
)
