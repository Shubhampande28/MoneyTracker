package com.moneytracker.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.AddTransactionSheet
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.FlowIncome
import com.moneytracker.ui.theme.FlowNavy
import com.moneytracker.ui.theme.FlowNavy2
import com.moneytracker.ui.theme.MoneyTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

@Composable
fun HomeScreen(
    onSeeTransactions: () -> Unit = {},
    onSendMoney: () -> Unit = {},
    onReceiveMoney: () -> Unit = {},
    onSubscriptions: () -> Unit = {},
    onProfile: () -> Unit = {},
    vm: HomeViewModel = viewModel(),
) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val userName by vm.userName.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    val month = YearMonth.now()
    val monthTxns = remember(transactions) { transactions.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == month } }
    val debits = remember(monthTxns) { monthTxns.filter { it.direction == Direction.DEBIT } }
    val credits = remember(monthTxns) { monthTxns.filter { it.direction == Direction.CREDIT } }
    val spend = debits.sumOf { it.amount }
    val received = credits.sumOf { it.amount }
    val weeklySpend = remember(debits) {
        val weekStart = LocalDate.now().minusDays(6)
        debits.filter { !epochToLocalDate(it.timestamp).isBefore(weekStart) }.sumOf { it.amount }
    }
    val demoTransactions = remember { homeDemoTransactions() }
    val displayTransactions = if (transactions.isEmpty()) demoTransactions else transactions
    val displaySpend = if (transactions.isEmpty()) demoTransactions.filter { it.direction == Direction.DEBIT }.sumOf { it.amount } else spend
    val displayReceived = if (transactions.isEmpty()) demoTransactions.filter { it.direction == Direction.CREDIT }.sumOf { it.amount } else received
    val displayWeeklySpend = if (transactions.isEmpty()) demoTransactions.filter { it.direction == Direction.DEBIT }.take(4).sumOf { it.amount } else weeklySpend
    val recent = remember(displayTransactions) { displayTransactions.sortedByDescending { it.timestamp }.take(3) }
    var showAddSheet by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(506.dp)
                .background(Brush.verticalGradient(listOf(FlowNavy2, FlowNavy))),
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
        ) {
            Spacer(Modifier.height(18.dp))
            Header(name = userName.orEmpty().ifBlank { "there" }, onProfile = onProfile)
            Spacer(Modifier.height(30.dp))
            BalanceBlock(spend = displaySpend, received = displayReceived)
            Spacer(Modifier.height(30.dp))
            QuickActions(
                onSendMoney = onSendMoney,
                onReceiveMoney = onReceiveMoney,
                onSubscriptions = onSubscriptions,
                onAddManual = { showAddSheet = true },
            )
            Spacer(Modifier.height(34.dp))
            TransactionsCard(recent, categoryById, onSeeTransactions)
            Spacer(Modifier.height(18.dp))
            WeeklyCard(displayWeeklySpend)
            Spacer(Modifier.height(112.dp))
        }
    }

    if (showAddSheet) {
        AddTransactionSheet(
            categories = categories,
            onAdd = { amount, direction, merchant, categoryId ->
                vm.addManual(amount, direction, merchant, categoryId)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false },
        )
    }
}

@Composable
private fun Header(name: String, onProfile: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text("Welcome back,", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.62f))
            Text(name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Box(Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 8.dp).size(8.dp).clip(CircleShape).background(Color(0xFFFF5B6E)))
            }
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(Color.White).clickable(onClick = onProfile),
                contentAlignment = Alignment.Center,
            ) {
                Text(name.firstOrNull()?.uppercase() ?: "M", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BalanceBlock(spend: Double, received: Double) {
    val animated by animateFloatAsState(spend.toFloat(), tween(700), label = "balance")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatRupees(animated.toDouble()), style = MaterialTheme.typography.displayLarge, color = Color.White)
        Spacer(Modifier.height(5.dp))
        Text("Spent this month", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.68f))
        Spacer(Modifier.height(8.dp))
        Text("${formatRupees(received)} received", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.56f))
    }
}

@Composable
private fun QuickActions(
    onSendMoney: () -> Unit,
    onReceiveMoney: () -> Unit,
    onSubscriptions: () -> Unit,
    onAddManual: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ActionButton(Icons.Filled.Send, "Send", onSendMoney)
        ActionButton(Icons.Filled.CallReceived, "Receive", onReceiveMoney)
        ActionButton(Icons.Filled.Subscriptions, "Subscriptions", onSubscriptions)
        ActionButton(Icons.Filled.EditNote, "Add Manual", onAddManual)
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.width(76.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.11f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(9.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun TransactionsCard(transactions: List<TransactionEntity>, categories: Map<Long, Category>, onSeeAll: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Transactions", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Row(Modifier.clickable(onClick = onSeeAll), verticalAlignment = Alignment.CenterVertically) {
                Text("See all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        if (transactions.isEmpty()) {
            Text("Your captured payments will appear here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            transactions.forEachIndexed { index, txn ->
                TransactionRow(txn, txn.categoryId?.let { categories[it] })
                if (index < transactions.lastIndex) Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun TransactionRow(txn: TransactionEntity, category: Category?) {
    val debit = txn.direction == Direction.DEBIT
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GradientAvatar(category?.icon ?: txn.counterparty.firstOrNull()?.uppercase() ?: "?", txn.counterparty.hashCode(), 42.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(txn.counterparty.ifBlank { "Unknown payment" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(epochToTime(txn.timestamp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            (if (debit) "-" else "+") + formatRupees(txn.amount),
            style = MaterialTheme.typography.titleMedium,
            color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit,
        )
    }
}

@Composable
private fun WeeklyCard(weeklySpend: Double) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Weekly spending: ${formatRupees(weeklySpend)}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            Text("You're staying on track with your weekly budget.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.size(70.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(FlowNavy2, FlowNavy))), contentAlignment = Alignment.Center) {
            Text("₹", color = FlowIncome, style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
        }
    }
}

private fun homeDemoTransactions(): List<TransactionEntity> {
    val zone = ZoneId.systemDefault()
    fun daysAgo(days: Long): Long = LocalDateTime.now().minusDays(days).atZone(zone).toInstant().toEpochMilli()
    return listOf(
        TransactionEntity(amount = 482.0, direction = Direction.DEBIT, counterparty = "Zomato order", sourceApp = "demo", timestamp = daysAgo(0), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 1250.0, direction = Direction.CREDIT, counterparty = "Received from Rohan", sourceApp = "demo", timestamp = daysAgo(1), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 299.0, direction = Direction.DEBIT, counterparty = "Spotify Subscription", sourceApp = "demo", timestamp = daysAgo(2), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 734.0, direction = Direction.DEBIT, counterparty = "Blinkit groceries", sourceApp = "demo", timestamp = daysAgo(3), rawNotificationText = "Demo transaction"),
        TransactionEntity(amount = 650.0, direction = Direction.DEBIT, counterparty = "Sent to Aman", sourceApp = "demo", timestamp = daysAgo(4), rawNotificationText = "Demo transaction"),
    )
}
