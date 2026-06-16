package com.moneytracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moneytracker.data.entity.MonitoredAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MonitoredAppDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(apps: List<MonitoredAppEntity>)

    @Query("SELECT * FROM monitored_apps ORDER BY displayName")
    fun observeAll(): Flow<List<MonitoredAppEntity>>

    /** Package names currently enabled — read by the listener service. */
    @Query("SELECT packageName FROM monitored_apps WHERE enabled = 1")
    suspend fun enabledPackageNames(): List<String>

    @Query("UPDATE monitored_apps SET enabled = :enabled WHERE packageName = :packageName")
    suspend fun setEnabled(packageName: String, enabled: Boolean)
}
