package com.moneytracker.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.analysis.NudgeEngine
import com.moneytracker.analysis.SubscriptionDetector
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.FlowChartPalette
import com.moneytracker.ui.theme.GradA
import com.moneytracker.ui.theme.GradC
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val headerFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
fun InsightsScreen(vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    val month = remember { YearMonth.now() }

    val monthDebits = remember(transactions) { transactions.filter { it.direction == Direction.DEBIT && YearMonth.from(epochToLocalDate(it.timestamp)) == month } }
    val total = monthDebits.sumOf { it.amount }

    val arcs = remember(monthDebits, categoryById) {
        monthDebits.groupBy { it.categoryId }.map { (id, l) ->
            val c = id?.let { categoryById[it] }
            ArcSlice(c?.name ?: "Others", c?.icon ?: "•", c?.color?.let { Color(it) }, l.sumOf { t -> t.amount })
        }.sortedByDescending { it.amount }
    }
    val subs = remember(transactions) { SubscriptionDetector.detect(transactions.filter { it.direction == Direction.DEBIT }) }
    val stories = remember(transactions, categories, budgets, subs) {
        NudgeEngine.nudges(LocalDate.now(), transactions, categories, budgets, subs)
    }
    val daysInMonth = month.lengthOfMonth()
    val daily = remember(monthDebits) { DoubleArray(daysInMonth).also { a -> monthDebits.forEach { a[epochToLocalDate(it.timestamp).dayOfMonth - 1] += it.amount } } }
    val leaders = remember(monthDebits) {
        monthDebits.groupBy { it.counterparty.ifBlank { "Unknown" } }.map { (n, l) -> n to l.sumOf { it.amount } }.sortedByDescending { it.second }.take(5)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Insights", style = MaterialTheme.typography.headlineMedium)
        Text(month.format(headerFmt), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))

        RingCard(arcs, total)
        Spacer(Modifier.height(20.dp))

        if (stories.isNotEmpty()) {
            Text("Your money stories", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            StoryRow(stories)
            Spacer(Modifier.height(20.dp))
        }

        Text("Spending heatmap", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        HeatmapCard(daily)
        Spacer(Modifier.height(20.dp))

        if (leaders.isNotEmpty()) {
            Text("Merchant leaderboard", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            LeaderboardCard(leaders)
        }
        Spacer(Modifier.height(120.dp))
    }
}

private data class ArcSlice(val label: String, val icon: String, val color: Color?, val amount: Double)

@Composable
private fun RingCard(arcs: List<ArcSlice>, total: Double) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(arcs.size, total) { anim.snapTo(0f); anim.animateTo(1f, tween(1100)) }
    GlassCard(Modifier.fillMaxWidth(), padding = 22.dp) {
        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(220.dp)) {
                val stroke = 26.dp.toPx()
                val d = size.minDimension - stroke
                val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                if (total <= 0) {
                    drawArc(Color(0x22FFFFFF), -90f, 360f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                } else {
                    var start = -90f
                    val sweepTotal = 360f * anim.value
                    var drawn = 0f
                    arcs.forEachIndexed { i, s ->
                        val full = (s.amount / total * 360.0).toFloat()
                        val sweep = full.coerceAtMost((sweepTotal - drawn).coerceAtLeast(0f))
                        if (sweep > 0f) drawArc((s.color ?: FlowChartPalette[i % FlowChartPalette.size]), start, sweep - 4f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
                        start += full; drawn += full
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("THIS MONTH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupees(total), style = MaterialTheme.typography.headlineMedium)
            }
        }
        Spacer(Modifier.height(8.dp))
        arcs.take(6).forEachIndexed { i, s ->
            val pct = if (total > 0) (s.amount / total * 100).toInt() else 0
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(s.color ?: FlowChartPalette[i % FlowChartPalette.size]))
                Spacer(Modifier.width(10.dp))
                Text("${s.icon} ${s.label}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatRupees(s.amount), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Text("$pct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StoryRow(stories: List<com.moneytracker.analysis.Nudge>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(stories) { i, n ->
            val accent = FlowChartPalette[i % FlowChartPalette.size]
            GlassCard(Modifier.width(230.dp), padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Text(n.emoji, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                }
                Spacer(Modifier.height(12.dp))
                Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Spacer(Modifier.height(3.dp))
                Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

@Composable
private fun HeatmapCard(daily: DoubleArray) {
    val accent = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val max = (daily.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Daily intensity", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        val cols = 7
        val rows = (daily.size + cols - 1) / cols
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        val v = daily.getOrElse(idx) { -1.0 }
                        val color = when {
                            v < 0 -> Color.Transparent
                            v == 0.0 -> empty
                            else -> accent.copy(alpha = (0.20f + 0.80f * (v / max)).toFloat().coerceIn(0.2f, 1f))
                        }
                        Box(Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(7.dp)).background(color))
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardCard(leaders: List<Pair<String, Double>>) {
    val max = leaders.maxOf { it.second }.coerceAtLeast(1.0)
    GlassCard(Modifier.fillMaxWidth()) {
        leaders.forEachIndexed { i, (name, amount) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(22.dp))
                GradientAvatar(name.firstOrNull()?.uppercase() ?: "?", name.hashCode(), 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(fraction = (amount / max).toFloat()).height(5.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(formatRupees(amount), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
