package com.moneytracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

/** Lightweight projection used by Insights for per-counterparty totals. */
data class CounterpartyTotal(
    val counterparty: String,
    val total: Double,
)

/** Lightweight projection used by Insights for per-category totals. */
data class CategoryTotal(
    val categoryId: Long?,
    val total: Double,
)

@Dao
interface TransactionDao {

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Query("SELECT COUNT(*) FROM transactions WHERE source_app = :sourceApp AND raw_notification_text = :rawText AND timestamp = :timestamp")
    suspend fun countDuplicate(sourceApp: String, rawText: String, timestamp: Long): Int

    /** True if a transaction was already captured from this exact notification key. */
    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE notification_key = :key)")
    suspend fun existsByNotificationKey(key: String): Boolean

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET category_id = :categoryId WHERE id = :id")
    suspend fun setCategory(id: Long, categoryId: Long?)

    /** Apply a category to all (uncategorized) transactions of a given merchant. */
    @Query("UPDATE transactions SET category_id = :categoryId WHERE counterparty = :merchant AND category_id IS NULL")
    suspend fun setCategoryForMerchant(merchant: String, categoryId: Long)

    @Query("UPDATE transactions SET counterparty = :name WHERE id = :id")
    suspend fun setCounterparty(id: Long, name: String)

    /** Edit the money fields of a captured/manual transaction (used by the detail sheet). */
    @Query("UPDATE transactions SET amount = :amount, direction = :direction WHERE id = :id")
    suspend fun setAmountDirection(id: Long, amount: Double, direction: Direction)

    @Query("UPDATE transactions SET timestamp = :timestamp WHERE id = :id")
    suspend fun setTimestamp(id: Long, timestamp: Long)

    @Query("UPDATE transactions SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String?)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** Sum of debits in a time window [start, end). */
    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
            "WHERE direction = 'DEBIT' AND timestamp >= :start AND timestamp < :end"
    )
    suspend fun totalSpentBetween(start: Long, end: Long): Double

    @Query(
        "SELECT counterparty, SUM(amount) AS total FROM transactions " +
            "WHERE direction = :direction AND timestamp >= :start AND timestamp < :end " +
            "GROUP BY counterparty ORDER BY total DESC LIMIT :limit"
    )
    suspend fun topCounterparties(
        direction: Direction,
        start: Long,
        end: Long,
        limit: Int,
    ): List<CounterpartyTotal>

    @Query(
        "SELECT category_id AS categoryId, SUM(amount) AS total FROM transactions " +
            "WHERE direction = 'DEBIT' AND timestamp >= :start AND timestamp < :end " +
            "GROUP BY category_id ORDER BY total DESC"
    )
    suspend fun spendByCategoryBetween(start: Long, end: Long): List<CategoryTotal>

    /** All transactions as a list (for CSV export). */
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun clear()
}
