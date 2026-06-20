package com.moneytracker.data

import android.content.Context
import com.moneytracker.data.dao.CategoryTotal
import com.moneytracker.data.dao.CounterpartyTotal
import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.MerchantRule
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import com.moneytracker.parser.MerchantCategorizer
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

    /** Add a transaction the user entered by hand (cash, or a payment the listener missed). */
    suspend fun addManualTransaction(
        amount: Double,
        direction: Direction,
        merchant: String,
        categoryId: Long?,
        timestamp: Long,
    ) = db.transactionDao().insert(
        TransactionEntity(
            amount = amount,
            direction = direction,
            counterparty = merchant.ifBlank { "Unknown" },
            categoryId = categoryId,
            sourceApp = "manual",
            accountHint = null,
            timestamp = timestamp,
            rawNotificationText = "Added manually",
        )
    )

    suspend fun allTransactions(): List<TransactionEntity> = db.transactionDao().getAll()

    suspend fun deleteTransaction(id: Long) = db.transactionDao().deleteById(id)

    suspend fun renameCounterparty(id: Long, name: String) =
        db.transactionDao().setCounterparty(id, name)

    /** Edit the amount, direction, date and note of an existing transaction. */
    suspend fun updateTransactionDetails(
        id: Long,
        amount: Double,
        direction: Direction,
        timestamp: Long,
        note: String?,
    ) {
        db.transactionDao().setAmountDirection(id, amount, direction)
        db.transactionDao().setTimestamp(id, timestamp)
        db.transactionDao().setNote(id, note)
    }

    /**
     * Assign a category to a transaction AND remember the rule so the same merchant is
     * auto-categorized in future. Also back-fills other uncategorized rows of that merchant.
     * Passing [remember] = false (e.g. "Clear category") just updates the one row.
     */
    suspend fun categorizeAndRemember(transaction: TransactionEntity, categoryId: Long?, remember: Boolean = true) {
        db.transactionDao().setCategory(transaction.id, categoryId)
        val merchant = transaction.counterparty
        if (categoryId == null || !remember || merchant.isBlank() || merchant == "Unknown") return
        db.merchantRuleDao().upsert(MerchantRule(merchant, categoryId))
        db.transactionDao().setCategoryForMerchant(merchant, categoryId)
    }

    /** Category id remembered for a merchant, if any (used on capture). */
    suspend fun ruleCategoryFor(merchant: String): Long? = db.merchantRuleDao().categoryFor(merchant)

    /**
     * Run the built-in merchant knowledge engine over every still-uncategorized transaction.
     * Returns how many were newly categorized.
     */
    suspend fun smartCategorizeUncategorized(): Int {
        val byName = db.categoryDao().getAll().associateBy { it.name }
        var count = 0
        db.transactionDao().getAll().filter { it.categoryId == null }.forEach { t ->
            val name = MerchantCategorizer.categoryNameFor(t.counterparty) ?: return@forEach
            val id = byName[name]?.id ?: return@forEach
            db.transactionDao().setCategory(t.id, id)
            count++
        }
        return count
    }

    // ── Categories ────────────────────────────────────────────────────────────────────────
    val categories: Flow<List<Category>> = db.categoryDao().observeAll()
    suspend fun categoryList(): List<Category> = db.categoryDao().getAll()
    suspend fun addCategory(category: Category): Long = db.categoryDao().insert(category)
    suspend fun updateCategory(category: Category) = db.categoryDao().update(category)
    suspend fun deleteCategory(category: Category) = db.categoryDao().delete(category)

    // ── Budgets ───────────────────────────────────────────────────────────────────────────
    val budgets: Flow<List<Budget>> = db.budgetDao().observeAll()
    suspend fun budgetList(): List<Budget> = db.budgetDao().getAll()
    suspend fun setBudget(categoryId: Long, monthlyLimit: Double) {
        if (monthlyLimit > 0) db.budgetDao().upsert(Budget(categoryId, monthlyLimit))
        else db.budgetDao().delete(categoryId)
    }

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

    /** Snapshot of all financial data for a JSON backup. */
    suspend fun backup(): BackupManager.Backup =
        BackupManager.Backup(
            categories = db.categoryDao().getAll(),
            budgets = db.budgetDao().getAll(),
            transactions = db.transactionDao().getAll(),
        )

    /**
     * Replace all financial data with a restored backup. Categories/budgets/transactions are
     * cleared and re-inserted with their original ids so references stay valid. Returns the
     * number of transactions restored.
     */
    suspend fun restore(backup: BackupManager.Backup): Int {
        db.transactionDao().clear()
        db.budgetDao().clear()
        db.categoryDao().clear()
        db.unparsedNotificationDao().clear()
        if (backup.categories.isNotEmpty()) db.categoryDao().insertAll(backup.categories)
        else db.categoryDao().insertAll(DefaultData.categories)
        backup.budgets.forEach { db.budgetDao().upsert(it) }
        if (backup.transactions.isNotEmpty()) db.transactionDao().insertAll(backup.transactions)
        return backup.transactions.size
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
