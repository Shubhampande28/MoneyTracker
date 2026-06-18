package com.moneytracker.ui.transactions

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.components.TransactionDetailSheet
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.home.HomeViewModel
import com.moneytracker.ui.theme.MoneyTheme

@Composable
fun TransactionsScreen(vm: HomeViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var query by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<Long?>(null) } // null = All
    var detailFor by remember { mutableStateOf<TransactionEntity?>(null) }

    val visible = remember(transactions, query, categoryFilter) {
        transactions.filter { t ->
            (categoryFilter == null || t.categoryId == categoryFilter) &&
                (query.isBlank() || t.counterparty.contains(query, ignoreCase = true) || formatRupees(t.amount).contains(query))
        }.sortedByDescending { it.timestamp }
    }
    val grouped = remember(visible) { visible.groupBy { epochToLocalDate(it.timestamp) }.toList().sortedByDescending { it.first } }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Activity", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        TextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search merchant or amount", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Chip("All", categoryFilter == null) { categoryFilter = null }
            }
            rowItems(categories) { c ->
                Chip("${c.icon} ${c.name}", categoryFilter == c.id) { categoryFilter = if (categoryFilter == c.id) null else c.id }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching activity", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                grouped.forEach { (date, dayTxns) ->
                    item(key = "h-$date") {
                        Text(dayHeader(date).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                    }
                    items(dayTxns, key = { it.id }) { t ->
                        Box(Modifier.animateItem()) {
                            TxnRow(t, t.categoryId?.let { categoryById[it] }) { detailFor = t }
                        }
                    }
                }
            }
        }
    }

    detailFor?.let { txn ->
        val live = transactions.firstOrNull { it.id == txn.id } ?: txn
        TransactionDetailSheet(
            txn = live, category = live.categoryId?.let { categoryById[it] }, categories = categories,
            onPickCategory = { vm.categorize(live, it) }, onRename = { vm.rename(live.id, it) },
            onDelete = { vm.delete(live.id); detailFor = null }, onDismiss = { detailFor = null },
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) }, shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White),
    )
}

@Composable
private fun TxnRow(t: TransactionEntity, cat: Category?, onClick: () -> Unit) {
    val debit = t.direction == Direction.DEBIT
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        GradientAvatar(cat?.icon ?: t.counterparty.firstOrNull()?.uppercase() ?: "?", t.counterparty.hashCode(), 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(t.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((cat?.name ?: "Uncategorized") + " · " + epochToTime(t.timestamp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text((if (debit) "−" else "+") + formatRupees(t.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit)
    }
}
