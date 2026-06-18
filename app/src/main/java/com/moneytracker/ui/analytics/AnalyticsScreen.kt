package com.moneytracker.ui.analytics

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.analysis.SpendingAnalytics
import com.moneytracker.analysis.SubscriptionDetector
import com.moneytracker.data.entity.Direction
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.components.GradientHero
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.insights.InsightsViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monShort = DateTimeFormatter.ofPattern("MMM")

@Composable
fun AnalyticsScreen(vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val debits = remember(transactions) { transactions.filter { it.direction == Direction.DEBIT } }
    val thisMonth = remember { YearMonth.now() }
    val monthDebits = remember(debits) { debits.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == thisMonth } }

    // Last 6 months spend
    val months = remember(debits) {
        (5 downTo 0).map { off ->
            val m = thisMonth.minusMonths(off.toLong())
            m to debits.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == m }.sumOf { it.amount }
        }
    }
    val timeBuckets = remember(monthDebits) { SpendingAnalytics.timeOfDay(monthDebits) }
    val appUsage = remember(monthDebits) { SpendingAnalytics.appUsage(monthDebits) }
    val subs = remember(debits) { SubscriptionDetector.detect(debits) }
    val forecast = remember(monthDebits) { SpendingAnalytics.forecast(monthDebits, LocalDate.now()) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Analytics", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(18.dp))

        // Forecast hero
        GradientHero(Modifier.fillMaxWidth()) {
            Text("PROJECTED MONTH-END", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(8.dp))
            Text(formatRupees(forecast), style = MaterialTheme.typography.displayMedium, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text("Based on your pace so far this month", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(16.dp))

        // Monthly trend
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Monthly spend", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            val max = months.maxOf { it.second }.coerceAtLeast(1.0)
            Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                months.forEach { (m, amt) ->
                    val isThis = m == thisMonth
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(Modifier.fillMaxWidth().height((110 * (amt / max)).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(8.dp))
                            .background(if (isThis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant))
                        Spacer(Modifier.height(6.dp))
                        Text(m.format(monShort), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // Time of day
        GlassCard(Modifier.fillMaxWidth()) {
            Text("When you spend", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            val max = timeBuckets.maxOf { it.amount }.coerceAtLeast(1.0)
            timeBuckets.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(86.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(fraction = (b.amount / max).toFloat()).height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.secondary))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(formatRupees(b.amount), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        // UPI app usage
        if (appUsage.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("App usage", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                val total = appUsage.sumOf { it.amount }.coerceAtLeast(1.0)
                appUsage.take(5).forEach { a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(a.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${(a.amount / total * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Text(formatRupees(a.amount), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Recurring
        GlassCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recurring payments", style = MaterialTheme.typography.titleMedium)
                if (subs.isNotEmpty()) Text("~${formatRupees(SubscriptionDetector.monthlyTotal(subs))}/mo", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            if (subs.isEmpty()) {
                Text("No recurring payments detected yet. They appear once a merchant bills you across two or more months.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                subs.forEach { s ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradientAvatar(s.merchant.firstOrNull()?.uppercase() ?: "?", s.merchant.hashCode(), 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.merchant, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("${s.occurrences} charges", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(formatRupees(s.monthlyAmount), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}
