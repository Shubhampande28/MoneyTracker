package com.moneytracker.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.CategoryPickerDialog
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.dayHeader
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.theme.CreditGreen
import com.moneytracker.ui.theme.DebitRed

@Composable
fun HomeScreen(modifier: Modifier = Modifier, vm: HomeViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var editing by remember { mutableStateOf<TransactionEntity?>(null) }

    if (transactions.isEmpty()) {
        EmptyState(modifier)
        return
    }

    // Group reverse-chronologically by day (list already sorted desc by timestamp).
    val grouped = remember(transactions) {
        transactions.groupBy { epochToLocalDate(it.timestamp) }
            .toList()
            .sortedByDescending { it.first }
    }

    LazyColumn(modifier.fillMaxSize()) {
        grouped.forEach { (date, dayTxns) ->
            val dayTotal = dayTxns.filter { it.direction == Direction.DEBIT }.sumOf { it.amount }
            item(key = "header-$date") {
                DateHeader(title = dayHeader(date), spent = dayTotal)
            }
            items(dayTxns, key = { it.id }) { txn ->
                TransactionRow(
                    txn = txn,
                    category = txn.categoryId?.let { categoryById[it] },
                    onClick = { editing = txn },
                )
                HorizontalDivider(thickness = 0.5.dp)
            }
        }
    }

    editing?.let { txn ->
        CategoryPickerDialog(
            categories = categories,
            selectedId = txn.categoryId,
            onPick = { catId ->
                vm.assignCategory(txn.id, catId)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun DateHeader(title: String, spent: Double) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (spent > 0) {
                Text(
                    "spent ${formatRupees(spent)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TransactionRow(txn: TransactionEntity, category: Category?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(category?.icon ?: "❓", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                txn.counterparty.ifBlank { "Unknown" },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                buildString {
                    append(category?.name ?: "Tap to categorize")
                    append(" · ")
                    append(epochToTime(txn.timestamp))
                    txn.accountHint?.let { append(" · "); append(it) }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        val debit = txn.direction == Direction.DEBIT
        Text(
            text = (if (debit) "-" else "+") + formatRupees(txn.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (debit) DebitRed else CreditGreen,
        )
    }
}

@Composable
private fun EmptyState(modifier: Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("No transactions yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(8.dp))
        Text(
            "Make or receive a UPI payment and it'll appear here automatically. " +
                "Notifications we can't read yet show up under Review.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
