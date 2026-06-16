package com.moneytracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.MoneyTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailSheet(
    txn: TransactionEntity,
    category: Category?,
    categories: List<Category>,
    onPickCategory: (Long?) -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renaming by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf(txn.counterparty) }
    val debit = txn.direction == Direction.DEBIT

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            // Header: avatar + amount
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientAvatar(symbol = category?.icon ?: txn.counterparty.firstOrNull()?.uppercase() ?: "?", seed = txn.counterparty.hashCode(), size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(txn.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.titleLarge)
                    Text(if (debit) "Debit" else "Credit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                (if (debit) "− " else "+ ") + formatRupees(txn.amount),
                style = MaterialTheme.typography.displayMedium,
                color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit,
            )

            Spacer(Modifier.height(20.dp))
            DetailRow("Category", category?.let { "${it.icon} ${it.name}" } ?: "Uncategorized")
            DetailRow("When", "${dayHeader(epochToLocalDate(txn.timestamp))} · ${epochToTime(txn.timestamp)}")
            DetailRow("Source app", txn.sourceApp)
            txn.accountHint?.let { DetailRow("Account", it) }

            Spacer(Modifier.height(14.dp))
            Text("ORIGINAL NOTIFICATION", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp)) {
                Text(txn.rawNotificationText, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(20.dp))
            Text("CATEGORIZE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = cat.id == txn.categoryId,
                        onClick = { onPickCategory(if (cat.id == txn.categoryId) null else cat.id) },
                        label = { Text("${cat.icon} ${cat.name}") },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            if (renaming) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Merchant / payer name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { renaming = false }) { Text("Cancel") }
                    TextButton(onClick = { onRename(nameText.trim()); renaming = false }) { Text("Save name") }
                }
            } else {
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { renaming = true }, modifier = Modifier.weight(1f)) { Text("Edit name") }
                    OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.width(200.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}
