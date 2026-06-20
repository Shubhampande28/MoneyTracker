package com.moneytracker.ui.insights

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.analysis.SpendingAnalytics
import com.moneytracker.data.entity.Direction
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.FlowChartPalette
import com.moneytracker.ui.theme.FlowPrimary
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val monthlyBudget by vm.monthlyBudget.collectAsState()
    var showBudgetDialog by remember { mutableStateOf(false) }
    val month = YearMonth.now()
    val currentDebits = remember(transactions) {
        transactions.filter { it.direction == Direction.DEBIT && YearMonth.from(epochToLocalDate(it.timestamp)) == month }
    }
    val monthSpent = remember(currentDebits) { currentDebits.sumOf { it.amount } }
    val forecast = remember(currentDebits) { SpendingAnalytics.forecast(currentDebits, LocalDate.now()) }
    val actualByCategory = remember(currentDebits) { currentDebits.groupBy { it.categoryId }.mapValues { it.value.sumOf { txn -> txn.amount } } }
    val dbBudgets = remember(budgets, categories) {
        val names = categories.associateBy { it.id }
        budgets.mapIndexed { index, budget ->
            val category = names[budget.categoryId]
            BudgetItem(
                category?.name ?: "Custom budget",
                budget.monthlyLimit,
                actualByCategory[budget.categoryId] ?: 0.0,
                budgetIcon(category?.name.orEmpty()),
                FlowChartPalette[index % FlowChartPalette.size],
            )
        }
    }
    val items = dbBudgets
    var selected by remember { mutableStateOf<BudgetItem?>(items.firstOrNull()) }
    var customName by remember { mutableStateOf("") }
    var customLimit by remember { mutableStateOf("") }
    LaunchedEffect(items) {
        if (selected == null || items.none { it.name == selected?.name }) selected = items.firstOrNull()
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Text("Budget Planning", style = MaterialTheme.typography.headlineMedium)
        Text("Budget vs actual for this month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        MonthlyPaceCard(spent = monthSpent, budget = monthlyBudget, forecast = forecast) { showBudgetDialog = true }

        selected?.let { BudgetVsActualCard(it) } ?: EmptyBudgetCard()
        Text("Budget Categories", style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) {
            Text("No budgets yet. Add one below or pick a suggestion.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            BudgetGrid(items, selected) { selected = it }
        }
        CustomizeBudgetCard(
            name = customName,
            limit = customLimit,
            onName = { customName = it },
            onLimit = { customLimit = it },
            onSave = {
                val amount = customLimit.replace(",", "").toDoubleOrNull()
                if (amount != null) {
                    vm.addCustomBudget(customName, amount)
                    customName = ""
                    customLimit = ""
                }
            },
        )
        Text("Known Suggestions", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            budgetSuggestions().forEach {
                AssistChip(onClick = { customName = it.first; customLimit = it.second.toInt().toString() }, label = { Text(it.first) })
            }
        }
        Spacer(Modifier.height(112.dp))
    }

    if (showBudgetDialog) {
        MonthlyBudgetDialog(
            current = monthlyBudget,
            onSave = { vm.setMonthlyBudget(it); showBudgetDialog = false },
            onDismiss = { showBudgetDialog = false },
        )
    }
}

@Composable
private fun MonthlyPaceCard(spent: Double, budget: Double, forecast: Double, onEdit: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Monthly budget", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (budget > 0) "Projected month-end vs your target" else "Set an overall monthly spending target",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onEdit) { Text(if (budget > 0) "Edit" else "Set") }
        }
        if (budget > 0) {
            Spacer(Modifier.height(14.dp))
            val ratio = (spent / budget).toFloat().coerceIn(0f, 1f)
            val over = spent > budget
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(ratio).height(8.dp).background(if (over) MaterialTheme.colorScheme.error else FlowPrimary))
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Spent", formatRupees(spent), if (over) MaterialTheme.colorScheme.error else FlowChartPalette[1])
                Metric("Projected", formatRupees(forecast), if (forecast > budget) MaterialTheme.colorScheme.error else FlowChartPalette[0])
                Metric("Target", formatRupees(budget), FlowPrimary)
            }
            Spacer(Modifier.height(12.dp))
            val onTrack = forecast <= budget * 1.02
            Text(
                if (onTrack) "✅ On track to stay within budget"
                else "⚠️ On pace to exceed by ${formatRupees(forecast - budget)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (onTrack) FlowChartPalette[1] else MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun MonthlyBudgetDialog(current: Double, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(if (current > 0) current.toLong().toString() else "") }
    val amount = text.replace(",", "").toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget") },
        text = {
            Column {
                Text("Set an overall monthly spending target. Leave empty (or 0) to remove it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Target (₹)") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(amount ?: 0.0) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private data class BudgetItem(val name: String, val budget: Double, val actual: Double, val icon: ImageVector, val color: Color)

@Composable
private fun BudgetVsActualCard(item: BudgetItem) {
    val progress by animateFloatAsState((item.actual / item.budget).toFloat().coerceIn(0f, 1.35f), tween(700), label = "budget-progress")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(item.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(item.icon, contentDescription = null, tint = item.color)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text("Budget vs actual", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = if (progress > 1f) MaterialTheme.colorScheme.error else item.color)
        }
        Spacer(Modifier.height(18.dp))
        BudgetLineChart(item, progress)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric("Budget", formatRupees(item.budget), item.color)
            Metric("Actual", formatRupees(item.actual), if (progress > 1f) MaterialTheme.colorScheme.error else FlowChartPalette[1])
            Metric("Left", formatRupees((item.budget - item.actual).coerceAtLeast(0.0)), FlowChartPalette[5])
        }
    }
}

@Composable
private fun BudgetLineChart(item: BudgetItem, progress: Float) {
    Canvas(Modifier.fillMaxWidth().height(132.dp)) {
        val baseline = size.height * 0.68f
        val actualLine = size.height * (0.82f - progress.coerceIn(0f, 1.25f) * 0.45f)
        drawLine(Color(0xFFE7EBF3), Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 2.dp.toPx())
        drawLine(item.color.copy(alpha = 0.32f), Offset(0f, baseline), Offset(size.width, baseline), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        val path = Path().apply {
            moveTo(0f, actualLine + 18.dp.toPx())
            cubicTo(size.width * 0.25f, actualLine - 32.dp.toPx(), size.width * 0.54f, actualLine + 34.dp.toPx(), size.width, actualLine)
        }
        drawPath(path, FlowChartPalette[1], style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(FlowChartPalette[1], 6.dp.toPx(), Offset(size.width, actualLine))
    }
}

@Composable
private fun Metric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BudgetGrid(items: List<BudgetItem>, selected: BudgetItem?, onSelect: (BudgetItem) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { item ->
                    BudgetTile(item, selected?.name == item.name, Modifier.weight(1f)) { onSelect(item) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BudgetTile(item: BudgetItem, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val progress = (item.actual / item.budget).toFloat().coerceIn(0f, 1f)
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(if (selected) item.color.copy(alpha = 0.10f) else Color.White).clickable(onClick = onClick).padding(16.dp)) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(item.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(item.icon, contentDescription = null, tint = item.color, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${formatRupees(item.actual)} of ${formatRupees(item.budget)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(progress).height(5.dp).background(if (item.actual > item.budget) MaterialTheme.colorScheme.error else item.color))
        }
    }
}

@Composable
private fun CustomizeBudgetCard(name: String, limit: String, onName: (String) -> Unit, onLimit: (String) -> Unit, onSave: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val valid = name.isNotBlank() && (limit.replace(",", "").toDoubleOrNull() ?: 0.0) > 0.0
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Customize Budget", style = MaterialTheme.typography.titleMedium)
                Text("Create any category you track manually", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { expanded = !expanded }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(" Add")
            }
        }
        AnimatedVisibility(expanded) {
            Column {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = name, onValueChange = onName, label = { Text("Category name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = limit, onValueChange = onLimit, label = { Text("Monthly limit") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Button(enabled = valid, onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                    Text("Save Budget")
                }
            }
        }
    }
}

@Composable
private fun EmptyBudgetCard() {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)) {
        Text("No budget selected", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("Create a budget to see actual spending plotted against your limit.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun budgetSuggestions() = listOf(
    "Grocery" to 9000.0,
    "Light bill" to 2500.0,
    "Petrol" to 5000.0,
    "Picing" to 1800.0,
    "Rent" to 25000.0,
    "Internet" to 1200.0,
    "School fees" to 8000.0,
    "Medicine" to 3500.0,
    "Eating out" to 4000.0,
    "Subscriptions" to 1500.0,
)

private fun budgetIcon(name: String): ImageVector = when {
    name.contains("grocery", true) -> Icons.Filled.ShoppingBasket
    name.contains("bill", true) || name.contains("light", true) -> Icons.Filled.Bolt
    name.contains("petrol", true) || name.contains("fuel", true) -> Icons.Filled.LocalGasStation
    name.contains("food", true) || name.contains("picing", true) -> Icons.Filled.Fastfood
    name.contains("internet", true) -> Icons.Filled.Wifi
    else -> Icons.Filled.ShoppingBasket
}
