package com.moneytracker.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.MoneyTheme
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailSheet(
    txn: TransactionEntity,
    category: Category?,
    categories: List<Category>,
    onPickCategory: (Long?) -> Unit,
    onRename: (String) -> Unit,
    onSaveEdits: (amount: Double, direction: Direction, timestamp: Long, note: String?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editing by remember(txn.id) { mutableStateOf(false) }
    var nameText by remember(txn.id) { mutableStateOf(txn.counterparty) }
    var amountText by remember(txn.id) { mutableStateOf(txn.amount.asAmountInput()) }
    var direction by remember(txn.id) { mutableStateOf(txn.direction) }
    var dateMillis by remember(txn.id) { mutableStateOf(txn.timestamp) }
    var noteText by remember(txn.id) { mutableStateOf(txn.note.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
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
            txn.note?.takeIf { it.isNotBlank() }?.let { DetailRow("Note", it) }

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
            if (editing) {
                EditPanel(
                    name = nameText,
                    amount = amountText,
                    direction = direction,
                    dateMillis = dateMillis,
                    note = noteText,
                    onName = { nameText = it },
                    onAmount = { amountText = it },
                    onDirection = { direction = it },
                    onPickDate = { showDatePicker = true },
                    onNote = { noteText = it },
                    onCancel = { editing = false },
                    onSave = {
                        val newAmount = amountText.replace(",", "").toDoubleOrNull()
                        if (newAmount != null && newAmount > 0.0) {
                            val trimmedName = nameText.trim()
                            if (trimmedName.isNotBlank() && trimmedName != txn.counterparty) onRename(trimmedName)
                            onSaveEdits(newAmount, direction, dateMillis, noteText.trim().ifBlank { null })
                            editing = false
                        }
                    },
                )
            } else {
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { editing = true }, modifier = Modifier.weight(1f)) { Text("Edit") }
                    OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        // The picker reports UTC midnight; keep the transaction's original time-of-day.
                        val pickedDate = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        val originalTime = Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault()).toLocalTime()
                        dateMillis = pickedDate.atTime(originalTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPanel(
    name: String,
    amount: String,
    direction: Direction,
    dateMillis: Long,
    note: String,
    onName: (String) -> Unit,
    onAmount: (String) -> Unit,
    onDirection: (Direction) -> Unit,
    onPickDate: () -> Unit,
    onNote: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val valid = (amount.replace(",", "").toDoubleOrNull() ?: 0.0) > 0.0
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(selected = direction == Direction.DEBIT, onClick = { onDirection(Direction.DEBIT) }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Spent") }
            SegmentedButton(selected = direction == Direction.CREDIT, onClick = { onDirection(Direction.CREDIT) }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Received") }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = amount, onValueChange = onAmount, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = name, onValueChange = onName, label = { Text("Merchant / payer name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onPickDate).padding(16.dp),
        ) {
            Text("Date: ${dayHeader(epochToLocalDate(dateMillis))} · ${epochToTime(dateMillis)}", style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = note, onValueChange = onNote, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
            Button(enabled = valid, onClick = onSave, modifier = Modifier.weight(1f)) { Text("Save") }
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

/** Render a stored amount as a clean editable string (no trailing ".0" for whole rupees). */
private fun Double.asAmountInput(): String =
    if (this % 1.0 == 0.0) toLong().toString() else toString()
