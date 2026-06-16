package com.moneytracker.ui.insights

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.DebitRed
import kotlin.math.abs

private val PieColors = listOf(
    Color(0xFF0B6E4F), Color(0xFFEFC14E), Color(0xFFC62828), Color(0xFF1565C0),
    Color(0xFF6A1B9A), Color(0xFF00838F), Color(0xFFEF6C00), Color(0xFF558B2F),
    Color(0xFF8D6E63), Color(0xFF455A64),
)

@Composable
fun InsightsScreen(modifier: Modifier = Modifier, vm: InsightsViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WeekComparisonCard(state)
        TopMerchantsCard(state.topMerchants)
        CategoryBreakdownCard(state.categories)
        Spacer(Modifier.height(8.dp))
    }
}

// ── This week vs last week ───────────────────────────────────────────────────────────────

@Composable
private fun WeekComparisonCard(state: InsightsUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("This week vs last week", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            val delta = state.weekDelta
            val nudge = when {
                state.lastWeekSpend == 0.0 && state.thisWeekSpend == 0.0 -> "No spending recorded yet."
                delta > 0 -> "You've spent ${formatRupees(abs(delta))} more than last week."
                delta < 0 -> "Nice — ${formatRupees(abs(delta))} less than last week."
                else -> "Exactly the same as last week."
            }
            Text(nudge, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            TwoBars(
                leftLabel = "Last week", leftValue = state.lastWeekSpend,
                rightLabel = "This week", rightValue = state.thisWeekSpend,
            )
        }
    }
}

@Composable
private fun TwoBars(leftLabel: String, leftValue: Double, rightLabel: String, rightValue: Double) {
    val max = maxOf(leftValue, rightValue, 1.0)
    Row(
        Modifier.fillMaxWidth().height(160.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Bar(leftLabel, leftValue, leftValue / max, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        Bar(rightLabel, rightValue, rightValue / max, DebitRed, Modifier.weight(1f))
    }
}

@Composable
private fun Bar(label: String, value: Double, fraction: Double, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Text(formatRupees(value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height((fraction * 110).dp.coerceAtLeast(4.dp))
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                .background(color),
        )
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

// ── Top 5 merchants this month ───────────────────────────────────────────────────────────

@Composable
private fun TopMerchantsCard(merchants: List<MerchantSpend>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Top merchants this month", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Where your UPI money went", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            if (merchants.isEmpty()) {
                Text("No spends recorded this month yet.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            val max = merchants.maxOf { it.amount }.coerceAtLeast(1.0)
            merchants.forEach { m ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(m.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(formatRupees(m.amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(fraction = (m.amount / max).toFloat())
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

// ── Month-over-month category breakdown (pie + legend) ───────────────────────────────────

@Composable
private fun CategoryBreakdownCard(categories: List<CategorySlice>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Category breakdown", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("This month vs last month", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))

            val withSpend = categories.filter { it.thisMonth > 0 }
            if (withSpend.isEmpty()) {
                Text("No categorized spends this month yet.", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            val total = withSpend.sumOf { it.thisMonth }

            Row(verticalAlignment = Alignment.CenterVertically) {
                PieChart(
                    values = withSpend.map { it.thisMonth },
                    colors = PieColors,
                    modifier = Modifier.size(120.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    withSpend.forEachIndexed { i, slice ->
                        val pct = (slice.thisMonth / total * 100).toInt()
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(PieColors[i % PieColors.size]))
                            Spacer(Modifier.width(8.dp))
                            Text("${slice.icon} ${slice.label}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text("$pct%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            // Month-over-month amounts with delta.
            withSpend.forEach { slice ->
                val delta = slice.thisMonth - slice.lastMonth
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${slice.icon} ${slice.label}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        buildString {
                            append(formatRupees(slice.thisMonth))
                            append("  (")
                            append(if (delta >= 0) "+" else "-")
                            append(formatRupees(abs(delta)))
                            append(" vs last mo)")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (delta > 0) DebitRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PieChart(values: List<Double>, colors: List<Color>, modifier: Modifier = Modifier) {
    val total = values.sum().coerceAtLeast(0.0001)
    Canvas(modifier) {
        var startAngle = -90f
        val diameter = minOf(size.width, size.height)
        val topLeft = androidx.compose.ui.geometry.Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f,
        )
        values.forEachIndexed { i, v ->
            val sweep = (v / total * 360.0).toFloat()
            drawArc(
                color = colors[i % colors.size],
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = Size(diameter, diameter),
            )
            startAngle += sweep
        }
    }
}
