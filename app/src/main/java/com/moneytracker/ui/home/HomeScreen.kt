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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.moneytracker.ui.components.TransactionDetailSheet
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        ) {
            item(key = "hero") {
                AiryHero(month, monthSpend, monthReceived, { month = month.minusMonths(1) }, { month = month.plusMonths(1) })
                Spacer(Modifier.height(18.dp))
                SearchField(query) { query = it }
                Spacer(Modifier.height(12.dp))
                Filters(filter) { filter = it }
                Spacer(Modifier.height(8.dp))
            }

            if (quiet) item(key = "quiet") { Spacer(Modifier.height(8.dp)); QuietBanner { bannerDismissed = true } }

            if (visible.isEmpty()) item(key = "empty") { EmptyState(query.isNotBlank() || filter != TxnFilter.ALL) }

            grouped.forEach { (date, dayTxns) ->
                item(key = "h-$date") { SectionLabel(dayHeader(date)) }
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
            text = { Text("Add", fontWeight = FontWeight.SemiBold) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    detailFor?.let { txn ->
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
    if (showAdd) {
        AddTransactionSheet(
            categories = categories,
            onAdd = { amount, dir, merchant, catId -> vm.addManual(amount, dir, merchant, catId); showAdd = false },
            onDismiss = { showAdd = false },
        )
    }
}

@Composable
private fun AiryHero(month: YearMonth, spend: Double, received: Double, onPrev: () -> Unit, onNext: () -> Unit) {
    val animated by animateFloatAsState(spend.toFloat(), tween(650), label = "spend")
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spent in ${month.format(monthFmt)}".uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(2.dp))
        Text(formatRupees(animated.toDouble()), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground)
        if (received > 0) {
            Spacer(Modifier.height(6.dp))
            Text("Received ${formatRupees(received)}", style = MaterialTheme.typography.bodyMedium, color = MoneyTheme.direction.credit)
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text("Search", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun Filters(filter: TxnFilter, onFilter: (TxnFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TxnFilter.entries.forEach { f ->
            val label = f.name.lowercase().replaceFirstChar { it.uppercase() }
            FilterChip(
                selected = filter == f,
                onClick = { onFilter(f) },
                label = { Text(label) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
private fun SectionLabel(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
}

@Composable
private fun SwipeRow(txn: TransactionEntity, category: Category?, onClick: () -> Unit, onDelete: () -> Unit, onQuickCategorize: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.EndToStart -> { onDelete(); true }
                SwipeToDismissBoxValue.StartToEnd -> { onQuickCategorize(); false }
                else -> false
            }
        },
    )
    SwipeToDismissBox(state = state, backgroundContent = { SwipeBg(state.dismissDirection) }) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) {
            TransactionRow(txn, category, onClick)
        }
    }
}

@Composable
private fun SwipeBg(direction: SwipeToDismissBoxValue) {
    val (color, text, align) = when (direction) {
        SwipeToDismissBoxValue.EndToStart -> Triple(MaterialTheme.colorScheme.error, "Delete", Alignment.CenterEnd)
        SwipeToDismissBoxValue.StartToEnd -> Triple(MaterialTheme.colorScheme.primary, "Categorize", Alignment.CenterStart)
        else -> Triple(Color.Transparent, "", Alignment.Center)
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(color).padding(horizontal = 22.dp), contentAlignment = align) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TransactionRow(txn: TransactionEntity, category: Category?, onClick: () -> Unit) {
    val symbol = category?.icon ?: txn.counterparty.firstOrNull()?.uppercase() ?: "?"
    val debit = txn.direction == Direction.DEBIT
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientAvatar(symbol = symbol, seed = txn.counterparty.hashCode(), size = 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(txn.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                (category?.name ?: "Uncategorized") + "  /  " + epochToTime(txn.timestamp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = (if (debit) "-" else "+") + formatRupees(txn.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit,
        )
    }
}

@Composable
private fun QuietBanner(onDismiss: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Nothing captured in a few days", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Keep transaction notifications on for your payment apps (silent is fine), or add a payment with +.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    }
}

@Composable
private fun EmptyState(filtered: Boolean) {
    val bob = androidx.compose.animation.core.rememberInfiniteTransition(label = "empty")
    val y by bob.animateFloat(
        0f, -10f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "bob",
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).offset(y = y.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Text(if (filtered) "Search" else "New", style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(14.dp))
        Text(if (filtered) "No matches" else "No transactions yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            if (filtered) "Try a different search or filter." else "Payments appear here automatically. Tap + to add one yourself.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
