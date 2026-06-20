package com.moneytracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 4,
    exportSchema = true,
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

        /**
         * v3 → v4: adds the nullable `note` column to `transactions`. Captured history can never
         * be re-derived (the source notifications are gone), so we migrate in place instead of
         * dropping the database. Add a new `Migration` here for every future schema change.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN note TEXT")
            }
        }

        /** All migrations, in order. Kept in one place so [build] and tests stay in sync. */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_3_4)

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "moneytracker.db")
                // Real migrations preserve captured transactions across app updates. A destructive
                // downgrade is only tolerated if the user somehow installs an older build.
                .addMigrations(*ALL_MIGRATIONS)
                .fallbackToDestructiveMigrationOnDowngrade()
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
