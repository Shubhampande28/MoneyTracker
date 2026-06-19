package com.moneytracker.ui.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.analysis.SubscriptionDetector
import com.moneytracker.data.entity.Direction
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.insights.InsightsViewModel
import com.moneytracker.ui.theme.FlowChartPalette
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val month = YearMonth.now()
    val hasRealData = transactions.isNotEmpty()
    val monthTxns = remember(transactions) { transactions.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == month } }
    val debits = monthTxns.filter { it.direction == Direction.DEBIT }
    val daily = remember(debits, hasRealData) {
        if (!hasRealData) {
            listOf(
                listOf(210.0, 70.0, 50.0, 90.0),
                listOf(150.0, 55.0, 35.0, 70.0),
                listOf(260.0, 95.0, 65.0, 120.0),
                listOf(190.0, 80.0, 45.0, 85.0),
                listOf(140.0, 60.0, 35.0, 70.0),
                listOf(230.0, 85.0, 55.0, 110.0),
                listOf(200.0, 75.0, 45.0, 95.0),
            )
        } else {
            val start = LocalDate.now().minusDays(6)
            (0..6).map { off ->
                val d = start.plusDays(off.toLong())
                val day = debits.filter { epochToLocalDate(it.timestamp) == d }
                val total = day.sumOf { it.amount }
                listOf(total * 0.42, total * 0.22, total * 0.18, total * 0.18)
            }
        }
    }
    val subs = remember(transactions, hasRealData) {
        if (hasRealData) SubscriptionDetector.detect(transactions.filter { it.direction == Direction.DEBIT }).map { it.merchant to it.monthlyAmount }
        else listOf("Spotify Subscription" to 5.99, "Youtube Membership" to 13.99, "Google Workspace" to 8.40)
    }

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        Text("Analytics", style = MaterialTheme.typography.headlineMedium)
        Text(if (hasRealData) "Charts from tracked payments" else "Mock analytics until payments are captured", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        DailyExpenseCard(daily)
        SpendRhythmCard(daily)
        SubscriptionList(subs)
        Spacer(Modifier.height(112.dp))
    }
}

@Composable
private fun DashboardCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text("View Report", style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun DailyExpenseCard(days: List<List<Double>>) {
    DashboardCard("Daily Expense", "Last 7 days by category") {
        val max = days.maxOf { it.sum() }.coerceAtLeast(1.0)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column {
                Text(formatRupees(days.sumOf { it.sum() }), style = MaterialTheme.typography.displayMedium)
                Text("Total tracked spend", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Peak ${formatRupees(max)}", style = MaterialTheme.typography.labelLarge, color = FlowChartPalette[3])
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().height(168.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { index, stacks ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(128.dp), contentAlignment = Alignment.BottomCenter) {
                        Canvas(Modifier.fillMaxWidth().height(128.dp)) {
                            val y = size.height * 0.18f
                            drawLine(Color(0xFFE8ECF4), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                            drawLine(Color(0xFFE8ECF4), Offset(0f, y * 2.4f), Offset(size.width, y * 2.4f), strokeWidth = 1.dp.toPx())
                        }
                        Column(Modifier.fillMaxWidth(0.72f).clip(RoundedCornerShape(9.dp)), verticalArrangement = Arrangement.Bottom) {
                            stacks.forEachIndexed { i, amount ->
                                Box(Modifier.fillMaxWidth().height((amount / max * 118).toFloat().dp.coerceAtLeast(5.dp)).background(FlowChartPalette[i % 4]))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(listOf("M", "T", "W", "T", "F", "S", "S")[index], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatRupees(stacks.sum()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Legend(listOf("Food" to FlowChartPalette[0], "Grocery" to FlowChartPalette[1], "Shopping" to FlowChartPalette[3], "Transport" to FlowChartPalette[2]))
    }
}

@Composable
private fun SpendRhythmCard(days: List<List<Double>>) {
    DashboardCard("Spend Rhythm", "Budget pressure line") {
        val totals = days.map { it.sum() }
        val max = totals.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        Canvas(Modifier.fillMaxWidth().height(118.dp)) {
            val step = size.width / (totals.lastIndex.coerceAtLeast(1))
            val points = totals.mapIndexed { index, value ->
                Offset(index * step, size.height - (value / max).toFloat() * (size.height - 16.dp.toPx()) - 8.dp.toPx())
            }
            points.zipWithNext().forEach { (a, b) ->
                drawLine(FlowChartPalette[4], a, b, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
            }
            points.forEach { drawCircle(Color.White, 7.dp.toPx(), it); drawCircle(FlowChartPalette[4], 4.dp.toPx(), it) }
        }
    }
}

@Composable
private fun OldDailyExpenseCardUnused(days: List<List<Double>>) {
    DashboardCard("Daily Expense", "Data from 1-12 Apr, 2024") {
        val max = days.maxOf { it.sum() }.coerceAtLeast(1.0)
        Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.Bottom) {
            days.forEach { stacks ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)), verticalArrangement = Arrangement.Bottom) {
                        stacks.forEachIndexed { i, amount ->
                            Box(Modifier.fillMaxWidth().height((amount / max * 108).toFloat().dp.coerceAtLeast(4.dp)).background(FlowChartPalette[i % 4]))
                        }
                    }
                }
            }
        }
        Legend(listOf("Food" to FlowChartPalette[0], "Grocery" to FlowChartPalette[1], "Shopping" to FlowChartPalette[3], "Transport" to FlowChartPalette[2]))
    }
}

@Composable
private fun SubscriptionList(items: List<Pair<String, Double>>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.take(4).forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(FlowChartPalette[index % FlowChartPalette.size].copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(if (index == 1) Icons.Filled.PlayArrow else Icons.Filled.Work, contentDescription = null, tint = FlowChartPalette[index % FlowChartPalette.size])
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.first, style = MaterialTheme.typography.labelLarge)
                    Text("Apr 03, 2024", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatRupees(item.second), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun Legend(items: List<Pair<String, Color>>) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(5.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
