package com.moneytracker.ui.settings

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.BackupManager
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.PreferencesRepository
import com.moneytracker.data.ThemeMode
import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.service.SmsBackfill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = MoneyRepository(app)
    private val prefs = PreferencesRepository(app)

    val monitoredApps: StateFlow<List<MonitoredAppEntity>> =
        repo.monitoredApps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val themeMode: StateFlow<ThemeMode> =
        prefs.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.DARK)

    val appLockEnabled: StateFlow<Boolean> =
        prefs.appLockEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val userName: StateFlow<String> =
        prefs.userName.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun setUserName(name: String) = viewModelScope.launch { prefs.setUserName(name) }

    val budgets: StateFlow<List<Budget>> =
        repo.budgets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setBudget(categoryId: Long, monthlyLimit: Double) =
        viewModelScope.launch { repo.setBudget(categoryId, monthlyLimit) }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setAppLockEnabled(enabled) }

    /** Re-show the one-time "turn on payment app notifications" setup screen. */
    fun rerunNotificationSetup() = viewModelScope.launch { prefs.setNotificationSetupDone(false) }

    /** Import recent bank/UPI SMS from the inbox; reports how many new transactions were added. */
    fun scanSmsInbox(onDone: (Int) -> Unit) = viewModelScope.launch {
        val inserted = withContext(Dispatchers.IO) { SmsBackfill.scan(getApplication()) }
        onDone(inserted)
    }

    fun setEnabled(packageName: String, enabled: Boolean) =
        viewModelScope.launch { repo.setAppEnabled(packageName, enabled) }

    fun clearAllData() = viewModelScope.launch { repo.clearAllData() }

    /** Runs the merchant knowledge engine over uncategorized transactions; returns count via [onDone]. */
    fun smartCategorize(onDone: (Int) -> Unit) =
        viewModelScope.launch { onDone(repo.smartCategorizeUncategorized()) }

    // ── Category management ───────────────────────────────────────────────────────────────
    fun addCategory(name: String, icon: String, color: Long) =
        viewModelScope.launch { repo.addCategory(Category(name = name, icon = icon, color = color)) }

    fun updateCategory(category: Category) = viewModelScope.launch { repo.updateCategory(category) }
    fun deleteCategory(category: Category) = viewModelScope.launch { repo.deleteCategory(category) }

    suspend fun exportCsv(): Uri = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val categories = repo.categoryList().associateBy { it.id }
        val txns = repo.allTransactions()
        val iso = DateTimeFormatter.ISO_LOCAL_DATE_TIME

        val sb = StringBuilder()
        sb.append("timestamp,direction,amount,counterparty,category,source_app,account_hint\n")
        txns.forEach { t ->
            val ts = Instant.ofEpochMilli(t.timestamp).atZone(ZoneId.systemDefault()).toLocalDateTime().format(iso)
            val category = t.categoryId?.let { categories[it]?.name } ?: ""
            sb.append(csv(ts)).append(',')
                .append(t.direction.name).append(',')
                .append(t.amount).append(',')
                .append(csv(t.counterparty)).append(',')
                .append(csv(category)).append(',')
                .append(csv(t.sourceApp)).append(',')
                .append(csv(t.accountHint ?: "")).append('\n')
        }

        val dir = File(app.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "moneytracker_export.csv")
        file.writeText(sb.toString())
        FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    private fun csv(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value

    // ── JSON backup / restore ─────────────────────────────────────────────────────────────

    /** Writes a full JSON backup to the cache and returns a shareable content Uri. */
    suspend fun exportJson(): Uri = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val backup = repo.backup()
        val json = BackupManager.toJson(backup.categories, backup.budgets, backup.transactions)
        val dir = File(app.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "moneytracker_backup.json")
        file.writeText(json)
        FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    /**
     * Reads a backup document from [uri] and replaces all data with it. Returns the number of
     * restored transactions on success, or null if the file could not be read/parsed.
     */
    fun importJson(uri: Uri, onDone: (Int?) -> Unit) = viewModelScope.launch {
        val restored = withContext(Dispatchers.IO) {
            runCatching {
                val app = getApplication<Application>()
                val json = app.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                    ?: return@runCatching null
                val backup = BackupManager.fromJson(json)
                repo.restore(backup)
            }.getOrNull()
        }
        onDone(restored)
    }
}
