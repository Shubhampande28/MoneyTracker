package com.moneytracker.data

import android.content.Context
import com.moneytracker.data.dao.CategoryTotal
import com.moneytracker.data.dao.CounterpartyTotal
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Single access point for all on-device data. Holds no network code by design — the app has
 * no INTERNET permission, so nothing here can reach off-device even by accident.
 */
class MoneyRepository(private val db: AppDatabase) {

    constructor(context: Context) : this(AppDatabase.get(context))

    // ── Transactions ──────────────────────────────────────────────────────────────────────
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()

    suspend fun setTransactionCategory(id: Long, categoryId: Long?) =
        db.transactionDao().setCategory(id, categoryId)

    suspend fun addTransaction(t: TransactionEntity) = db.transactionDao().insert(t)

    suspend fun allTransactions(): List<TransactionEntity> = db.transactionDao().getAll()

    // ── Categories ────────────────────────────────────────────────────────────────────────
    val categories: Flow<List<Category>> = db.categoryDao().observeAll()
    suspend fun categoryList(): List<Category> = db.categoryDao().getAll()

    // ── Unparsed ──────────────────────────────────────────────────────────────────────────
    val unparsed: Flow<List<UnparsedNotification>> = db.unparsedNotificationDao().observeActive()
    suspend fun dismissUnparsed(id: Long) = db.unparsedNotificationDao().dismiss(id)

    // ── Monitored apps ────────────────────────────────────────────────────────────────────
    val monitoredApps: Flow<List<MonitoredAppEntity>> = db.monitoredAppDao().observeAll()
    suspend fun setAppEnabled(packageName: String, enabled: Boolean) =
        db.monitoredAppDao().setEnabled(packageName, enabled)

    // ── Insights aggregates ───────────────────────────────────────────────────────────────
    suspend fun totalSpentBetween(start: Long, end: Long): Double =
        db.transactionDao().totalSpentBetween(start, end)

    suspend fun topCounterparties(direction: Direction, start: Long, end: Long, limit: Int): List<CounterpartyTotal> =
        db.transactionDao().topCounterparties(direction, start, end, limit)

    suspend fun spendByCategoryBetween(start: Long, end: Long): List<CategoryTotal> =
        db.transactionDao().spendByCategoryBetween(start, end)

    // ── Data management ───────────────────────────────────────────────────────────────────
    suspend fun clearAllData() {
        db.transactionDao().clear()
        db.unparsedNotificationDao().clear()
    }

    companion object {
        /** Time-window helpers (device local time zone), used by Insights and the weekly nudge. */
        private val zone: ZoneId get() = ZoneId.systemDefault()

        private fun startOfDayMillis(date: LocalDate): Long =
            date.atStartOfDay(zone).toInstant().toEpochMilli()

        /** [start, end) epoch-millis for the ISO week (Mon–Sun) containing [today]. */
        fun weekRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return startOfDayMillis(monday) to startOfDayMillis(monday.plusWeeks(1))
        }

        fun lastWeekRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
            val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return startOfDayMillis(monday.minusWeeks(1)) to startOfDayMillis(monday)
        }

        /** [start, end) epoch-millis for the calendar month containing [today]. */
        fun monthRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
            val first = today.with(TemporalAdjusters.firstDayOfMonth())
            return startOfDayMillis(first) to startOfDayMillis(first.plusMonths(1))
        }

        fun lastMonthRange(today: LocalDate = LocalDate.now()): Pair<Long, Long> {
            val first = today.with(TemporalAdjusters.firstDayOfMonth())
            return startOfDayMillis(first.minusMonths(1)) to startOfDayMillis(first)
        }
    }
}
