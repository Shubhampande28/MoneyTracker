package com.moneytracker.ui.profile

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.home.HomeViewModel
import com.moneytracker.ui.settings.SettingsViewModel
import com.moneytracker.ui.theme.HeroBrush
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val sinceFmt = DateTimeFormatter.ofPattern("MMM yyyy")

@Composable
fun ProfileScreen(home: HomeViewModel = viewModel(), settings: SettingsViewModel = viewModel()) {
    val context = LocalContext.current
    val transactions by home.transactions.collectAsState()
    val lockEnabled by settings.appLockEnabled.collectAsState()
    val userName by settings.userName.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf(false) }

    val accessGranted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    val since = remember(transactions) {
        transactions.minOfOrNull { it.timestamp }?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(sinceFmt)
        } ?: "today"
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(20.dp))
        // Header (tap to edit name)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { editName = true }) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(HeroBrush), contentAlignment = Alignment.Center) {
                Text(userName.firstOrNull()?.uppercase() ?: "🙂", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(userName.ifBlank { "Set your name" }, style = MaterialTheme.typography.headlineMedium, maxLines = 1)
                Text("Tap to edit · FlowMoney", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("✏️", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(18.dp))

        // Stats
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("${transactions.size}", "Transactions\ntracked", Modifier.weight(1f))
            StatCard(since, "Tracking\nsince", Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))

        // Notification access
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notification access", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(if (accessGranted) "Enabled · capturing payments" else "Disabled · capture is off", style = MaterialTheme.typography.bodyMedium, color = if (accessGranted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                }
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (accessGranted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error))
            }
            Spacer(Modifier.height(12.dp))
            SettingRow("🔔", "Manage notification access") { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        Spacer(Modifier.height(16.dp))

        // Security
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("🔒", modifier = Modifier.width(34.dp))
                Column(Modifier.weight(1f)) {
                    Text("App lock", style = MaterialTheme.typography.bodyLarge)
                    Text("Require fingerprint / PIN to open", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = lockEnabled, onCheckedChange = { settings.setAppLockEnabled(it) })
            }
        }
        Spacer(Modifier.height(16.dp))

        // Data
        GlassCard(Modifier.fillMaxWidth()) {
            SettingRow("📤", "Export data (CSV)") {
                scope.launch {
                    val uri = settings.exportCsv()
                    val share = Intent(Intent.ACTION_SEND).apply { type = "text/csv"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    context.startActivity(Intent.createChooser(share, "Export FlowMoney CSV"))
                }
            }
            Spacer(Modifier.height(6.dp))
            SettingRow("✨", "Smart-categorize transactions") {
                settings.smartCategorize { n ->
                    android.widget.Toast.makeText(context, if (n == 0) "Nothing new to categorize" else "Categorized $n transactions ✨", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            Spacer(Modifier.height(6.dp))
            SettingRow("🗑️", "Clear all data") { confirmClear = true }
        }
        Spacer(Modifier.height(16.dp))

        GlassCard(Modifier.fillMaxWidth()) {
            Text("About", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("FlowMoney · v1.0\nYour personal financial intelligence assistant. 100% on-device — no internet permission, ever.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(120.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all data?") },
            text = { Text("Permanently deletes all transactions and review items on this device. Categories and settings are kept.") },
            confirmButton = { TextButton(onClick = { settings.clearAllData(); confirmClear = false }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }

    if (editName) {
        var text by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("Your name") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { settings.setUserName(text.trim()); editName = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    GlassCard(modifier, padding = 16.dp) {
        Text(value, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingRow(emoji: String, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, modifier = Modifier.width(34.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
