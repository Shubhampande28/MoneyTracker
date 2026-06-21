package com.moneytracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.moneytracker.data.entity.UnparsedNotification
import kotlinx.coroutines.flow.Flow

@Dao
interface UnparsedNotificationDao {

    @Insert
    suspend fun insert(notification: UnparsedNotification): Long

    @Query("SELECT COUNT(*) FROM unparsed_notifications WHERE source_app = :sourceApp AND raw_text = :rawText AND timestamp = :timestamp")
    suspend fun countDuplicate(sourceApp: String, rawText: String, timestamp: Long): Int

    /** True if an unparsed row was already captured from this exact notification key. */
    @Query("SELECT EXISTS(SELECT 1 FROM unparsed_notifications WHERE notification_key = :key)")
    suspend fun existsByNotificationKey(key: String): Boolean

    /** Active (not yet reviewed) items, newest first — drives the Review screen. */
    @Query("SELECT * FROM unparsed_notifications WHERE dismissed = 0 ORDER BY timestamp DESC")
    fun observeActive(): Flow<List<UnparsedNotification>>

    /** Everything, newest first — used by the Phase-1 raw-capture debug list. */
    @Query("SELECT * FROM unparsed_notifications ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<UnparsedNotification>>

    @Query("UPDATE unparsed_notifications SET dismissed = 1 WHERE id = :id")
    suspend fun dismiss(id: Long)

    @Query("DELETE FROM unparsed_notifications")
    suspend fun clear()
}
