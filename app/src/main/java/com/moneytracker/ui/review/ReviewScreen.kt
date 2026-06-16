package com.moneytracker.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import com.moneytracker.ui.components.GlassCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.UnparsedNotification
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.dayHeader

@Composable
fun ReviewScreen(modifier: Modifier = Modifier, vm: ReviewViewModel = viewModel()) {
    val items by vm.unparsed.collectAsState()
    val categories by vm.categories.collectAsState()
    var converting by remember { mutableStateOf<UnparsedNotification?>(null) }

    if (items.isEmpty()) {
        Column(
            modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Nothing to review 🎉", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Notifications we couldn't read automatically land here so you can add them " +
                    "manually. They also help us improve the parser.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { n ->
            GlassCard(Modifier.fillMaxWidth(), padding = 0.dp) {
                Column(Modifier.padding(14.dp)) {
                    Text(n.sourceApp, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(4.dp))
                    Text(n.rawText, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${dayHeader(epochToLocalDate(n.timestamp))} · ${epochToTime(n.timestamp)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { vm.dismiss(n.id) }) { Text("Dismiss") }
                        TextButton(onClick = { converting = n }) { Text("Add as transaction") }
                    }
                }
            }
        }
    }

    converting?.let { source ->
        ConvertDialog(
            source = source,
            categories = categories,
            onConfirm = { amount, dir, name, catId ->
                vm.convert(source, amount, dir, name, catId)
                converting = null
            },
            onDismiss = { converting = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConvertDialog(
    source: UnparsedNotification,
    categories: List<com.moneytracker.data.entity.Category>,
    onConfirm: (Double, Direction, String, Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf(Direction.DEBIT) }
    var name by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    val amount = amountText.replace(",", "").toDoubleOrNull()
    val valid = amount != null && amount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add transaction") },
        text = {
            Column {
                Text(source.rawText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = direction == Direction.DEBIT,
                        onClick = { direction = Direction.DEBIT },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("Debit") }
                    SegmentedButton(
                        selected = direction == Direction.CREDIT,
                        onClick = { direction = Direction.CREDIT },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("Credit") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Merchant / payer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = cat.id == categoryId,
                            onClick = { categoryId = if (categoryId == cat.id) null else cat.id },
                            label = { Text("${cat.icon} ${cat.name}") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(amount!!, direction, name, categoryId) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
