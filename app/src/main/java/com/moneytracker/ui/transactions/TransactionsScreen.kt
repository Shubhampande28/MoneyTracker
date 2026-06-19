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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.clip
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
import java.time.LocalDateTime
import java.time.ZoneId

@Composable
fun TransactionsScreen(
    title: String = "Transactions",
    directionFilter: Direction? = null,
    vm: HomeViewModel = viewModel(),
) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var query by remember { mutableStateOf("") }
    var detailFor by remember { mutableStateOf<TransactionEntity?>(null) }

    val displayTransactions = if (transactions.isEmpty()) remember { demoTransactions() } else transactions
    val visible = remember(displayTransactions, query, directionFilter) {
        displayTransactions.filter { txn ->
            (directionFilter == null || txn.direction == directionFilter) &&
            query.isBlank() ||
                ((directionFilter == null || txn.direction == directionFilter) &&
                    (txn.counterparty.contains(query, ignoreCase = true) ||
                        formatRupees(txn.amount).contains(query)))
        }.sortedByDescending { it.timestamp }
    }
    val grouped = remember(visible) {
        visible.groupBy { epochToLocalDate(it.timestamp) }.toList().sortedByDescending { it.first }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 22.dp)) {
        Spacer(Modifier.height(12.dp))
        Header(title)
        Spacer(Modifier.height(18.dp))
        SearchBox(query) { query = it }
        Spacer(Modifier.height(18.dp))

        LazyColumn(contentPadding = PaddingValues(bottom = 108.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (visible.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        Text("No matching transactions", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            grouped.forEach { (date, dayTxns) ->
                item(key = "h-$date") {
                    Text(dayHeader(date).uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item(key = "card-$date") {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(16.dp)) {
                        dayTxns.forEachIndexed { index, txn ->
                            TxnRow(txn, txn.categoryId?.let { categoryById[it] }) { detailFor = txn }
                            if (index < dayTxns.lastIndex) Spacer(Modifier.height(18.dp))
                        }
                    }
                }
            }
        }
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
}

@Composable
private fun Header(title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.ArrowBackIos, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.width(18.dp))
    }
}

@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text("Search", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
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
private fun TxnRow(txn: TransactionEntity, category: Category?, onClick: () -> Unit) {
    val debit = txn.direction == Direction.DEBIT
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        GradientAvatar(category?.icon ?: txn.counterparty.firstOrNull()?.uppercase() ?: "?", txn.counterparty.hashCode(), 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(txn.counterparty.ifBlank { "Unknown payment" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(epochToTime(txn.timestamp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            (if (debit) "-" else "+") + formatRupees(txn.amount),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit,
        )
    }
}

private fun demoTransactions(): List<TransactionEntity> {
    val zone = ZoneId.systemDefault()
    fun daysAgo(days: Long, hourOffset: Long = 0): Long =
        LocalDateTime.now().minusDays(days).minusHours(hourOffset).atZone(zone).toInstant().toEpochMilli()

    return listOf(
        TransactionEntity(amount = 482.0, direction = Direction.DEBIT, counterparty = "Zomato order", sourceApp = "demo", timestamp = daysAgo(0), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 1250.0, direction = Direction.CREDIT, counterparty = "Received from Rohan", sourceApp = "demo", timestamp = daysAgo(0, 2), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 734.0, direction = Direction.DEBIT, counterparty = "Blinkit groceries", sourceApp = "demo", timestamp = daysAgo(1), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 299.0, direction = Direction.DEBIT, counterparty = "Spotify Subscription", sourceApp = "demo", timestamp = daysAgo(2), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 2200.0, direction = Direction.CREDIT, counterparty = "Salary advance", sourceApp = "demo", timestamp = daysAgo(3), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 650.0, direction = Direction.DEBIT, counterparty = "Sent to Aman", sourceApp = "demo", timestamp = daysAgo(4), rawNotificationText = "Demo transaction"),
    )
}
