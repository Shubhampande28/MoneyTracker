package com.moneytracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.moneytracker.data.dao.BudgetDao
import com.moneytracker.data.dao.CategoryDao
import com.moneytracker.data.dao.MerchantRuleDao
import com.moneytracker.data.dao.MonitoredAppDao
import com.moneytracker.data.dao.TransactionDao
import com.moneytracker.data.dao.UnparsedNotificationDao
import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.MerchantRule
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification

@Database(
    entities = [
        TransactionEntity::class,
        UnparsedNotification::class,
        Category::class,
        MonitoredAppEntity::class,
        MerchantRule::class,
        Budget::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun unparsedNotificationDao(): UnparsedNotificationDao
    abstract fun categoryDao(): CategoryDao
    abstract fun monitoredAppDao(): MonitoredAppDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "moneytracker.db")
                // Schema changes during development simply rebuild the local DB. Captured data
                // is re-derived from notifications going forward; nothing leaves the device.
                .fallbackToDestructiveMigration()
                .build()

        /**
         * Idempotently seeds default categories + monitored apps. Called on app start so it
         * also self-heals after a destructive migration (which drops the seeded rows but does
         * not re-run the onCreate callback). Safe to call repeatedly — it only inserts when missing.
         */
        suspend fun ensureSeeded(db: AppDatabase) {
            if (db.categoryDao().count() == 0) db.categoryDao().insertAll(DefaultData.categories)
            db.monitoredAppDao().insertAll(DefaultData.monitoredApps) // IGNORE on conflict
        }
    }
}
