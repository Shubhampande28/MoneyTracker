package com.moneytracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.moneytracker.data.dao.CategoryDao
import com.moneytracker.data.dao.MonitoredAppDao
import com.moneytracker.data.dao.TransactionDao
import com.moneytracker.data.dao.UnparsedNotificationDao
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.data.entity.UnparsedNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TransactionEntity::class,
        UnparsedNotification::class,
        Category::class,
        MonitoredAppEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun unparsedNotificationDao(): UnparsedNotificationDao
    abstract fun categoryDao(): CategoryDao
    abstract fun monitoredAppDao(): MonitoredAppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }

        private fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "moneytracker.db")
                .addCallback(SeedCallback(context))
                .build()
    }

    /** Seeds default categories and monitored apps the first time the DB is created. */
    private class SeedCallback(private val context: Context) : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            // Use the singleton DAOs on a background scope; safe because onCreate runs once.
            CoroutineScope(Dispatchers.IO).launch {
                val database = get(context)
                database.categoryDao().insertAll(DefaultData.categories)
                database.monitoredAppDao().insertAll(DefaultData.monitoredApps)
            }
        }
    }
}
