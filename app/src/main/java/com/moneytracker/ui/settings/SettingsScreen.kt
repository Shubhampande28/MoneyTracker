package com.moneytracker.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.ThemeMode
import com.moneytracker.data.entity.Category
import com.moneytracker.ui.components.GlassCard
import kotlinx.coroutines.launch

private val CategoryColors = listOf(
    0xFFFF6B8A, 0xFF8A7CFF, 0xFFE9C46A, 0xFF5AC8FA, 0xFFB388FF,
    0xFF53E0A3, 0xFF7DD3C0, 0xFFFFB74D, 0xFF9D9AB8, 0xFFE57373,
)

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, vm: SettingsViewModel = viewModel()) {
    val context = LocalContext.current
    val apps by vm.monitoredApps.collectAsState()
    val categories by vm.categories.collectAsState()
    val themeMode by vm.themeMode.collectAsState()
    val lockEnabled by vm.appLockEnabled.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val budgetByCat = remember(budgets) { budgets.associateBy { it.categoryId } }
    val scope = rememberCoroutineScope()

    var confirmClear by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var addingCategory by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Category?>(null) }

    val accessGranted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Appearance
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Appearance")
            Spacer(Modifier.height(10.dp))
            ThemeSelector(themeMode) { vm.setThemeMode(it) }
        }

        // Security
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionTitle("App lock")
                    Text("Require fingerprint / face / PIN to open the app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = lockEnabled, onCheckedChange = { vm.setAppLockEnabled(it) })
            }
        }

        // Privacy
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("🔒 Private by design")
            Spacer(Modifier.height(4.dp))
            Text(
                "No internet permission. Your transactions are computed and stored only on this device. Export and sharing are always your explicit choice.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Notification access
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Notification access")
            Spacer(Modifier.height(4.dp))
            Text(
                if (accessGranted) "✅ Granted" else "⚠️ Not granted — capture won't work",
                style = MaterialTheme.typography.bodyMedium,
                color = if (accessGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                Text("Open Notification Access settings")
            }
        }

        // Capture health guidance
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Make sure capture works")
            Spacer(Modifier.height(4.dp))
            Text(
                "MoneyTracker only sees a payment if its app shows a notification. Keep transaction " +
                    "notifications ON for your payment apps — they can be silent, just not turned off. " +
                    "If an app never notifies (some banks only send SMS), add those payments with + on Home.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)) }
                    .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }) { Text("Open app notification settings") }
        }

        // Budgets
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Monthly budgets")
            Text("Tap a category to set a monthly limit. You'll get a nudge as you approach it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            categories.forEachIndexed { i, cat ->
                val limit = budgetByCat[cat.id]?.monthlyLimit
                Row(Modifier.fillMaxWidth().clickable { editingBudget = cat }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Color(cat.color)), contentAlignment = Alignment.Center) { Text(cat.icon) }
                    Spacer(Modifier.width(12.dp))
                    Text(cat.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        if (limit != null) "₹${limit.toLong()}/mo" else "Set",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (limit != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    )
                }
                if (i < categories.lastIndex) HorizontalDivider(thickness = 0.5.dp)
            }
        }

        // Categories
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Categories")
                TextButton(onClick = { addingCategory = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null); Text(" Add")
                }
            }
            categories.forEachIndexed { i, cat ->
                Row(
                    Modifier.fillMaxWidth().clickable { editingCategory = cat }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(cat.color)), contentAlignment = Alignment.Center) {
                        Text(cat.icon)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(cat.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text("Edit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                if (i < categories.lastIndex) HorizontalDivider(thickness = 0.5.dp)
            }
        }

        // Monitored apps
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Monitored apps")
            Text("Only notifications from enabled apps are read.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            apps.forEachIndexed { i, app ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = app.enabled, onCheckedChange = { vm.setEnabled(app.packageName, it) })
                }
                if (i < apps.lastIndex) HorizontalDivider(thickness = 0.5.dp)
            }
        }

        // Data
        GlassCard(Modifier.fillMaxWidth()) {
            SectionTitle("Data")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                vm.smartCategorize { n ->
                    android.widget.Toast.makeText(
                        context,
                        if (n == 0) "Nothing new to categorize" else "Smart-categorized $n transactions ✨",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }) { Text("✨  Smart-categorize transactions") }
            Spacer(Modifier.height(8.dp))
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                scope.launch {
                    val uri = vm.exportCsv()
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Export transactions CSV"))
                }
            }) { Text("Export to CSV") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { confirmClear = true }) {
                Text("Clear all data", color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all data?") },
            text = { Text("This permanently deletes all captured transactions and review items on this device. Categories and app settings are kept.") },
            confirmButton = { TextButton(onClick = { vm.clearAllData(); confirmClear = false }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }

    if (addingCategory) {
        CategoryEditorDialog(
            initial = null,
            onSave = { name, icon, color -> vm.addCategory(name, icon, color); addingCategory = false },
            onDismiss = { addingCategory = false },
            onDelete = null,
        )
    }
    editingCategory?.let { cat ->
        CategoryEditorDialog(
            initial = cat,
            onSave = { name, icon, color -> vm.updateCategory(cat.copy(name = name, icon = icon, color = color)); editingCategory = null },
            onDismiss = { editingCategory = null },
            onDelete = { vm.deleteCategory(cat); editingCategory = null },
        )
    }
    editingBudget?.let { cat ->
        BudgetDialog(
            category = cat,
            current = budgetByCat[cat.id]?.monthlyLimit,
            onSave = { limit -> vm.setBudget(cat.id, limit); editingBudget = null },
            onDismiss = { editingBudget = null },
        )
    }
}

@Composable
private fun BudgetDialog(category: Category, current: Double?, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current?.toLong()?.toString() ?: "") }
    val amount = text.replace(",", "").toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${category.icon} ${category.name} budget") },
        text = {
            Column {
                Text("Set a monthly spending limit. Leave empty (or 0) to remove it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, label = { Text("Monthly limit (₹)") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(amount ?: 0.0) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSelector(mode: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { i, m ->
            SegmentedButton(
                selected = mode == m,
                onClick = { onSelect(m) },
                shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
            ) { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
    initial: Category?,
    onSave: (String, String, Long) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var icon by remember { mutableStateOf(initial?.icon ?: "🏷️") }
    var color by remember { mutableStateOf(initial?.color ?: CategoryColors.first()) }
    val valid = name.isNotBlank() && icon.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Edit category") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = icon, onValueChange = { if (it.length <= 2) icon = it }, label = { Text("Emoji") }, singleLine = true, modifier = Modifier.width(120.dp))
                Spacer(Modifier.height(12.dp))
                Text("Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryColors.forEach { c ->
                        val selected = c == color
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = c },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onSave(name.trim(), icon.trim(), color) }) { Text("Save") } },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
