package com.moneytracker.ui.settings

import android.app.Application
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moneytracker.data.MoneyRepository
import com.moneytracker.data.entity.MonitoredAppEntity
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

    val monitoredApps: StateFlow<List<MonitoredAppEntity>> =
        repo.monitoredApps.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { repo.setAppEnabled(packageName, enabled) }
    }

    fun clearAllData() {
        viewModelScope.launch { repo.clearAllData() }
    }

    /**
     * Writes all transactions to a CSV file in the app's cache and returns a shareable content
     * Uri (via FileProvider). The file never leaves the device unless the user explicitly picks
     * a share target — and even then it's the user's action, not the app phoning home.
     */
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

    /** Minimal RFC-4180 CSV escaping. */
    private fun csv(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value
}
