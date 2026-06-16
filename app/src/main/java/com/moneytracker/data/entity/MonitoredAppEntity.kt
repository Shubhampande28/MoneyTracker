package com.moneytracker.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A payment/bank app whose notifications we watch. The Settings screen toggles [enabled];
 * the NotificationListenerService only processes notifications from enabled packages.
 */
@Entity(tableName = "monitored_apps")
data class MonitoredAppEntity(
    @PrimaryKey
    val packageName: String,

    val displayName: String,

    val enabled: Boolean = true,
)
