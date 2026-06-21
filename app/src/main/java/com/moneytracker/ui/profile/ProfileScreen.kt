package com.moneytracker.ui.profile

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.ui.home.HomeViewModel
import com.moneytracker.ui.settings.SettingsViewModel
import com.moneytracker.ui.theme.FlowPrimary
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val sinceFmt = DateTimeFormatter.ofPattern("MMM yyyy")

@Composable
fun ProfileScreen(home: HomeViewModel = viewModel(), settings: SettingsViewModel = viewModel()) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val transactions by home.transactions.collectAsState()
    val lockEnabled by settings.appLockEnabled.collectAsState()
    val userName by settings.userName.collectAsState()
    val monitoredApps by settings.monitoredApps.collectAsState()
    val scope = rememberCoroutineScope()
    var editName by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) settings.importJson(uri) { count ->
            Toast.makeText(
                context,
                if (count == null) "Couldn't restore — invalid backup file" else "Restored $count transactions ✅",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    // Re-check capture health every time the screen resumes (e.g. after returning from Settings).
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessGranted by remember { mutableStateOf(isListenerEnabled(context)) }
    var batteryExempt by remember { mutableStateOf(isBatteryExempt(context)) }
    var smsGranted by remember { mutableStateOf(isSmsGranted(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessGranted = isListenerEnabled(context)
                batteryExempt = isBatteryExempt(context)
                smsGranted = isSmsGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun scanSms() = settings.scanSmsInbox { n ->
        Toast.makeText(
            context,
            if (n == 0) "No new transactions found in recent SMS" else "Imported $n transaction(s) from SMS ✅",
            Toast.LENGTH_LONG,
        ).show()
    }
    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        smsGranted = result[Manifest.permission.READ_SMS] == true
        if (smsGranted) scanSms()
    }
    val since = remember(transactions) {
        transactions.minOfOrNull { it.timestamp }?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().format(sinceFmt)
        } ?: "Today"
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Header()
        Spacer(Modifier.height(18.dp))
        AccountHeader(userName, onEdit = { editName = true })
        Spacer(Modifier.height(24.dp))

        Section("Tracking") {
            SettingRow(Icons.Filled.AccountBalanceWallet, "Transactions Tracked", "${transactions.size} payments captured")
            SettingRow(Icons.Filled.Category, "Budget Categories", "Customize from the Budget tab")
            SettingRow(Icons.Filled.Notifications, "Notification Capture", if (accessGranted) "Enabled for supported apps" else "Permission needed") {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            SettingRow(Icons.Filled.NotificationsActive, "Payment App Alerts", "Make sure your apps can notify") {
                settings.rerunNotificationSetup()
            }
            SettingRow(
                Icons.Filled.Sms,
                "SMS Capture",
                if (smsGranted) "On — tap to import recent bank SMS" else "Read bank & UPI payment texts",
            ) {
                if (smsGranted) scanSms()
                else smsPermissionLauncher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS))
            }
        }
        Spacer(Modifier.height(18.dp))
        Section("Background activity") {
            Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBubble(Icons.Filled.BatterySaver)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("Run in background", style = MaterialTheme.typography.labelLarge)
                    Text(
                        if (batteryExempt) "Allowed — capture won't be delayed" else "Restricted — payments may be delayed",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (batteryExempt) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
                if (batteryExempt) {
                    Text("On", style = MaterialTheme.typography.labelLarge, color = FlowPrimary)
                } else {
                    TextButton(onClick = { requestBatteryExemption(context) }) { Text("Allow") }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        MonitoredAppsSection(monitoredApps.filter { it.enabled })
        Spacer(Modifier.height(18.dp))
        Section("Account & Security") {
            Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBubble(Icons.Filled.Lock)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("App Lock", style = MaterialTheme.typography.labelLarge)
                    Text("Fingerprint / Face ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = lockEnabled, onCheckedChange = { settings.setAppLockEnabled(it) })
            }
            SettingRow(Icons.Filled.Security, "Privacy", "On-device only")
        }
        Spacer(Modifier.height(18.dp))
        Section("Data") {
            SettingRow(Icons.Filled.Download, "Export Data", "CSV file") {
                scope.launch {
                    val uri = settings.exportCsv()
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Export MoneyTracker CSV"))
                }
            }
            SettingRow(Icons.Filled.Backup, "Backup", "Full restorable JSON backup") {
                scope.launch {
                    val uri = settings.exportJson()
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Back up MoneyTracker data"))
                }
            }
            SettingRow(Icons.Filled.Restore, "Restore", "Replace data from a backup file") { confirmRestore = true }
            SettingRow(Icons.Filled.Security, "Clear All Data", "Delete captured activity") { confirmClear = true }
        }
        Spacer(Modifier.height(110.dp))
    }

    if (editName) {
        var text by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("Your name") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it.take(24) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { settings.setUserName(text.trim()); editName = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } },
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            title = { Text("Restore from backup?") },
            text = { Text("This replaces all current transactions, categories and budgets with the contents of the backup file you pick. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                }) { Text("Choose file") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Cancel") } },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all data?") },
            text = { Text("This permanently deletes all transactions and review items on this device.") },
            confirmButton = { TextButton(onClick = { settings.clearAllData(); confirmClear = false }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitoredAppsSection(apps: List<com.moneytracker.data.entity.MonitoredAppEntity>) {
    var expanded by remember { mutableStateOf(false) }
    Section("Monitored Apps") {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(Icons.Filled.Notifications)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("${apps.size} apps enabled", style = MaterialTheme.typography.labelLarge)
                Text("UPI, banks, food, grocery, shopping, travel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (expanded) "Hide" else "View", style = MaterialTheme.typography.labelLarge, color = FlowPrimary)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = if (expanded) 10.dp else 0.dp)) {
            listOf("UPI", "Banks", "Food", "Grocery", "Shopping", "Travel", "Health", "Subscriptions").forEach {
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 6.dp)) {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        AnimatedVisibility(expanded) {
            Column {
                apps.sortedBy { it.displayName }.forEachIndexed { index, app ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.displayName, style = MaterialTheme.typography.labelLarge)
                            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (index < apps.lastIndex) HorizontalDivider(thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun Header() {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.ArrowBackIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text("Account", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        Spacer(Modifier.width(18.dp))
    }
}

@Composable
private fun AccountHeader(name: String, onEdit: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onEdit), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(Color(0xFFEAF1FF)), contentAlignment = Alignment.Center) {
            Text(name.firstOrNull()?.uppercase() ?: "M", style = MaterialTheme.typography.displayMedium, color = FlowPrimary)
            Box(Modifier.align(Alignment.BottomEnd).size(17.dp).clip(CircleShape).background(FlowPrimary))
        }
        Spacer(Modifier.height(10.dp))
        Text(name.ifBlank { "Set your name" }, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("moneytracker@local.app", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp), content = content)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = onClick != null) { onClick?.invoke() }.padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun IconBubble(icon: ImageVector) {
    Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFFEAF1FF)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = FlowPrimary, modifier = Modifier.size(17.dp))
    }
}

private fun isListenerEnabled(context: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

private fun isSmsGranted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

private fun isBatteryExempt(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(true)
}

private fun requestBatteryExemption(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
        )
    }.onFailure {
        runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }
}
