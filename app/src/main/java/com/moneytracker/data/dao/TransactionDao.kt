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

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("UPDATE transactions SET category_id = :categoryId WHERE id = :id")
    suspend fun setCategory(id: Long, categoryId: Long?)

    /** Apply a category to all (uncategorized) transactions of a given merchant. */
    @Query("UPDATE transactions SET category_id = :categoryId WHERE counterparty = :merchant AND category_id IS NULL")
    suspend fun setCategoryForMerchant(merchant: String, categoryId: Long)

    @Query("UPDATE transactions SET counterparty = :name WHERE id = :id")
    suspend fun setCounterparty(id: Long, name: String)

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
