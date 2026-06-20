package com.moneytracker.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneytracker.data.DefaultData
import com.moneytracker.data.entity.MonitoredAppEntity
import com.moneytracker.ui.theme.FlowPrimary

/**
 * One-time first-run step that helps the user make sure the PAYMENT apps themselves are allowed to
 * post notifications. The OS forbids an app from toggling another app's notifications, so we can't
 * do it silently — instead we list the payment apps that are actually installed and deep-link the
 * user straight to each app's notification settings.
 */
@Composable
fun NotificationSetupScreen(onContinue: () -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager

    // Only show apps the user actually has installed (needs the <queries> manifest entry).
    val installed = remember {
        DefaultData.monitoredApps.filter { runCatching { pm.getLaunchIntentForPackage(it.packageName) != null }.getOrDefault(false) }
            .sortedBy { it.displayName }
    }

    fun openAppNotificationSettings(packageName: String) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)) }
                .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(FlowPrimary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = FlowPrimary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Turn on payment alerts", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "MoneyTracker can only record a payment if the app that made it shows a notification. " +
                "Android won't let us switch those on for you, so please make sure notifications are ON " +
                "for the apps below. Tap an app to open its notification settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (installed.isEmpty()) {
                item {
                    Text(
                        "We couldn't list your apps automatically. Use the button below to open the full " +
                            "list of app notifications and switch on your UPI, bank and shopping apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(installed, key = { it.packageName }) { app ->
                AppRow(app) { openAppNotificationSettings(app.packageName) }
            }
        }

        OutlinedButton(
            onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)) }
                    .onFailure { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
        ) { Text("Open all app notifications") }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = FlowPrimary, contentColor = Color.White),
        ) { Text("Done, continue", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AppRow(app: MonitoredAppEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(FlowPrimary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Text(app.displayName.firstOrNull()?.uppercase() ?: "?", color = FlowPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.displayName, style = MaterialTheme.typography.labelLarge)
            Text("Tap to open notification settings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
