package com.moneytracker.ui.home

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.AddTransactionSheet
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.components.GradientHero
import com.moneytracker.ui.components.TransactionDetailSheet
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.HeroBrush
import com.moneytracker.ui.theme.MoneyTheme
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private enum class TxnFilter { ALL, DEBIT, CREDIT }
private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
fun HomeScreen(modifier: Modifier = Modifier, vm: HomeViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var month by remember { mutableStateOf(YearMonth.now()) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(TxnFilter.ALL) }
    var detailFor by remember { mutableStateOf<TransactionEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var bannerDismissed by remember { mutableStateOf(false) }

    // Quiet-capture detection: there is history, but nothing in the last few days.
    val lastCapture = transactions.maxOfOrNull { it.timestamp }
    val quiet = !bannerDismissed && lastCapture != null &&
        (System.currentTimeMillis() - lastCapture) > 5L * 24 * 60 * 60 * 1000

    val monthTxns = remember(transactions, month) {
        transactions.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == month }
    }
    val monthSpend = monthTxns.filter { it.direction == Direction.DEBIT }.sumOf { it.amount }
    val monthReceived = monthTxns.filter { it.direction == Direction.CREDIT }.sumOf { it.amount }

    val visible = remember(monthTxns, query, filter) {
        monthTxns.filter { t ->
            (filter == TxnFilter.ALL ||
                (filter == TxnFilter.DEBIT && t.direction == Direction.DEBIT) ||
                (filter == TxnFilter.CREDIT && t.direction == Direction.CREDIT)) &&
                (query.isBlank() || t.counterparty.contains(query, ignoreCase = true))
        }
    }
    val grouped = remember(visible) {
        visible.groupBy { epochToLocalDate(it.timestamp) }.toList().sortedByDescending { it.first }
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "hero") {
                SpendHero(month, monthSpend, monthReceived, onPrev = { month = month.minusMonths(1) }, onNext = { month = month.plusMonths(1) })
                Spacer(Modifier.height(8.dp))
                SearchAndFilters(query, { query = it }, filter, { filter = it })
            }

            if (quiet) {
                item(key = "quiet") { QuietBanner(onDismiss = { bannerDismissed = true }) }
            }

            if (visible.isEmpty()) {
                item(key = "empty") { EmptyState(query.isNotBlank() || filter != TxnFilter.ALL) }
            }

            grouped.forEach { (date, dayTxns) ->
                item(key = "header-$date") { SectionLabel(dayHeader(date)) }
                items(dayTxns, key = { it.id }) { txn ->
                    Box(Modifier.animateItem()) {
                        SwipeRow(
                            txn = txn,
                            category = txn.categoryId?.let { categoryById[it] },
                            onClick = { detailFor = txn },
                            onDelete = { vm.delete(txn.id) },
                            onQuickCategorize = { detailFor = txn },
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Add") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (showAdd) {
        AddTransactionSheet(
            categories = categories,
            onAdd = { amount, dir, merchant, catId -> vm.addManual(amount, dir, merchant, catId); showAdd = false },
            onDismiss = { showAdd = false },
        )
    }

    detailFor?.let { txn ->
        // Use the freshest copy from the list so edits reflect immediately.
        val live = transactions.firstOrNull { it.id == txn.id } ?: txn
        TransactionDetailSheet(
            txn = live,
            category = live.categoryId?.let { categoryById[it] },
            categories = categories,
            onPickCategory = { vm.categorize(live, it) },
            onRename = { vm.rename(live.id, it) },
            onDelete = { vm.delete(live.id); detailFor = null },
            onDismiss = { detailFor = null },
        )
    }
}

@Composable
private fun SpendHero(month: YearMonth, monthSpend: Double, received: Double, onPrev: () -> Unit, onNext: () -> Unit) {
    val animated by animateFloatAsState(targetValue = monthSpend.toFloat(), animationSpec = tween(700), label = "spend")
    GradientHero(brush = HeroBrush, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("SPENT · ${month.format(monthFmt).uppercase()}", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Row {
                IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month", tint = Color.White) }
                IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month", tint = Color.White) }
            }
        }
        Text(formatRupees(animated.toDouble()), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("↓ received  ", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            Text(formatRupees(received), style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
    }
}

@Composable
private fun SearchAndFilters(query: String, onQuery: (String) -> Unit, filter: TxnFilter, onFilter: (TxnFilter) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text("Search merchant") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TxnFilter.entries.forEach { f ->
            FilterChip(
                selected = filter == f,
                onClick = { onFilter(f) },
                label = { Text(f.name.lowercase().replaceFirstChar { it.uppercase() }) },
            )
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp),
    )
}

@Composable
private fun SwipeRow(
    txn: TransactionEntity,
    category: Category?,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onQuickCategorize: () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> { onDelete(); true }
                SwipeToDismissBoxValue.StartToEnd -> { onQuickCategorize(); false }
                else -> false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        backgroundContent = { SwipeBackground(state.dismissDirection) },
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            TransactionRow(txn, category, onClick)
        }
    }
}

@Composable
private fun SwipeBackground(direction: SwipeToDismissBoxValue) {
    val (color, text, align) = when (direction) {
        SwipeToDismissBoxValue.EndToStart -> Triple(MoneyTheme.direction.debit, "Delete", Alignment.CenterEnd)
        SwipeToDismissBoxValue.StartToEnd -> Triple(MaterialTheme.colorScheme.primary, "Categorize", Alignment.CenterStart)
        else -> Triple(Color.Transparent, "", Alignment.Center)
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(color).padding(horizontal = 24.dp), contentAlignment = align) {
        Text(text, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TransactionRow(txn: TransactionEntity, category: Category?, onClick: () -> Unit) {
    val symbol = category?.icon ?: txn.counterparty.firstOrNull()?.uppercase() ?: "?"
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientAvatar(symbol = symbol, seed = txn.counterparty.hashCode())
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(txn.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    append(category?.name ?: "Tap to categorize")
                    append("  ·  ")
                    append(epochToTime(txn.timestamp))
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        val debit = txn.direction == Direction.DEBIT
        Text(
            text = (if (debit) "− " else "+ ") + formatRupees(txn.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit,
        )
    }
}

@Composable
private fun QuietBanner(onDismiss: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔕", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Nothing captured in a few days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Make sure transaction notifications are ON for your payment apps (silent is fine). You can also add a payment manually with +.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    }
}

@Composable
private fun EmptyState(filtered: Boolean) {
    val bob = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
    val y by bob.animateFloat(
        0f, -12f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "bob",
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (filtered) "🔍" else "🪙", style = MaterialTheme.typography.displayMedium, modifier = Modifier.offset(y = y.dp))
        Spacer(Modifier.height(12.dp))
        Text(if (filtered) "No matches" else "No transactions yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            if (filtered) "Try a different search or filter." else "Make or receive a UPI payment and it'll appear here automatically.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
