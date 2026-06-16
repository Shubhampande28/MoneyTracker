package com.moneytracker.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.analysis.Nudge
import com.moneytracker.analysis.NudgeEngine
import com.moneytracker.analysis.NudgeTone
import com.moneytracker.analysis.Subscription
import com.moneytracker.analysis.SubscriptionDetector
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.components.GradientHero
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.HeroBrush
import com.moneytracker.ui.theme.MoneyTheme
import com.moneytracker.ui.theme.Violet
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy")
private val DonutPalette = listOf(
    Color(0xFF8A7CFF), Color(0xFFD8FF6B), Color(0xFF53E0A3), Color(0xFFFF6B8A),
    Color(0xFF5AC8FA), Color(0xFFE9C46A), Color(0xFFB388FF), Color(0xFF7DD3C0),
)

private data class Drill(val title: String, val txns: List<TransactionEntity>)
data class CategorySlice(val categoryId: Long?, val label: String, val icon: String, val thisMonth: Double, val lastMonth: Double)

@Composable
fun InsightsScreen(modifier: Modifier = Modifier, vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var month by remember { mutableStateOf(YearMonth.now()) }
    var drill by remember { mutableStateOf<Drill?>(null) }

    fun inMonth(t: TransactionEntity, m: YearMonth) = YearMonth.from(epochToLocalDate(t.timestamp)) == m
    val monthDebits = remember(transactions, month) { transactions.filter { it.direction == Direction.DEBIT && inMonth(it, month) } }
    val prevDebits = remember(transactions, month) { transactions.filter { it.direction == Direction.DEBIT && inMonth(it, month.minusMonths(1)) } }
    val monthSpend = monthDebits.sumOf { it.amount }
    val prevSpend = prevDebits.sumOf { it.amount }

    // Per-day spend for the sparkline + daily bars.
    val daysInMonth = month.lengthOfMonth()
    val dailySpend = remember(monthDebits, month) {
        DoubleArray(daysInMonth).also { arr ->
            monthDebits.forEach { arr[epochToLocalDate(it.timestamp).dayOfMonth - 1] += it.amount }
        }
    }
    val isCurrentMonth = month == YearMonth.now()
    val daysElapsed = if (isCurrentMonth) LocalDate.now().dayOfMonth else daysInMonth
    val avgPerDay = if (daysElapsed > 0) monthSpend / daysElapsed else 0.0
    val biggest = monthDebits.maxOfOrNull { it.amount } ?: 0.0

    val topMerchants = remember(monthDebits) {
        monthDebits.groupBy { it.counterparty.ifBlank { "Unknown" } }
            .map { (n, l) -> n to l.sumOf { it.amount } }.sortedByDescending { it.second }.take(5)
    }
    val slices = remember(monthDebits, prevDebits, categoryById) {
        val tc = monthDebits.groupBy { it.categoryId }.mapValues { it.value.sumOf { t -> t.amount } }
        val pc = prevDebits.groupBy { it.categoryId }.mapValues { it.value.sumOf { t -> t.amount } }
        (tc.keys + pc.keys).map { id ->
            val c = id?.let { categoryById[it] }
            CategorySlice(id, c?.name ?: "Uncategorized", c?.icon ?: "❓", tc[id] ?: 0.0, pc[id] ?: 0.0)
        }.sortedByDescending { it.thisMonth }
    }

    // Smart analytics (all on-device).
    val budgets by vm.budgets.collectAsState()
    val allDebits = remember(transactions) { transactions.filter { it.direction == Direction.DEBIT } }
    val subscriptions = remember(allDebits) { SubscriptionDetector.detect(allDebits) }
    val nudges = remember(transactions, categories, budgets, subscriptions) {
        NudgeEngine.nudges(LocalDate.now(), transactions, categories, budgets, subscriptions)
    }
    val budgetProgress = remember(budgets, monthDebits, categoryById) {
        budgets.mapNotNull { b ->
            categoryById[b.categoryId]?.let { c ->
                BudgetProgress(c, monthDebits.filter { it.categoryId == b.categoryId }.sumOf { it.amount }, b.monthlyLimit)
            }
        }.sortedByDescending { it.spent / it.limit }
    }

    // Drive entrance/draw-in animations; replay on month change.
    val anim = remember { Animatable(0f) }
    LaunchedEffect(month, monthDebits.size) { anim.snapTo(0f); anim.animateTo(1f, tween(950)) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (nudges.isNotEmpty()) NudgesRow(nudges)
        MonthHero(month, monthSpend, prevSpend, dailySpend, daysElapsed, anim.value, { month = month.minusMonths(1) }, { month = month.plusMonths(1) })
        StatChips(avgPerDay, biggest, monthDebits.size, slices.firstOrNull())
        DailyBarsCard(dailySpend, daysElapsed, isCurrentMonth, anim.value)
        CategoryDonutCard(slices, anim.value) { drill = Drill(it.label, monthDebits.filter { t -> t.categoryId == it.categoryId }) }
        if (budgetProgress.isNotEmpty()) BudgetsCard(budgetProgress, anim.value)
        if (subscriptions.isNotEmpty()) SubscriptionsCard(subscriptions, categoryById)
        TopMerchantsCard(topMerchants, anim.value) { (n, _) -> drill = Drill(n, monthDebits.filter { it.counterparty.ifBlank { "Unknown" } == n }) }
        Spacer(Modifier.height(8.dp))
    }

    drill?.let { d -> DrillSheet(d, categoryById) { drill = null } }
}

// ── Hero with count-up + sparkline ───────────────────────────────────────────────────────

@Composable
private fun MonthHero(month: YearMonth, spend: Double, prevSpend: Double, daily: DoubleArray, daysElapsed: Int, anim: Float, onPrev: () -> Unit, onNext: () -> Unit) {
    val shown by animateFloatAsState(spend.toFloat(), tween(800), label = "spend")
    GradientHero(brush = HeroBrush, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("SPENT", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prev", tint = Color.White) }
                Text(month.format(monthFmt), style = MaterialTheme.typography.labelLarge, color = Color.White)
                IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = Color.White) }
            }
        }
        Text(formatRupees(shown.toDouble()), style = MaterialTheme.typography.displayMedium, color = Color.White)
        Spacer(Modifier.height(4.dp))
        val delta = spend - prevSpend
        val txt = when {
            prevSpend == 0.0 -> "first month of tracking"
            delta > 0 -> "▲ ${formatRupees(abs(delta))} vs last month"
            delta < 0 -> "▼ ${formatRupees(abs(delta))} vs last month"
            else -> "same as last month"
        }
        Text(txt, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(14.dp))
        Sparkline(daily, daysElapsed, anim, Modifier.fillMaxWidth().height(56.dp))
    }
}

@Composable
private fun Sparkline(daily: DoubleArray, daysElapsed: Int, anim: Float, modifier: Modifier) {
    val n = daysElapsed.coerceAtLeast(2)
    val max = (daily.take(daysElapsed).maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun pt(i: Int): Offset {
            val x = w * i / (n - 1).toFloat()
            val y = h - (daily.getOrElse(i) { 0.0 } / max * h).toFloat()
            return Offset(x, y)
        }
        val visible = (n * anim).toInt().coerceIn(1, n)
        val line = Path().apply { moveTo(pt(0).x, pt(0).y); for (i in 1 until visible) lineTo(pt(i).x, pt(i).y) }
        val fill = Path().apply {
            addPath(line); lineTo(pt(visible - 1).x, h); lineTo(0f, h); close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0f))))
        drawPath(line, Color.White, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

// ── Stat chips ───────────────────────────────────────────────────────────────────────────

@Composable
private fun StatChips(avgPerDay: Double, biggest: Double, count: Int, top: CategorySlice?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatChip("Avg / day", formatRupees(avgPerDay), Modifier.weight(1f))
        StatChip("Biggest", formatRupees(biggest), Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatChip("Transactions", count.toString(), Modifier.weight(1f))
        StatChip("Top category", top?.let { "${it.icon} ${it.label}" } ?: "—", Modifier.weight(1f))
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier) {
    GlassCard(modifier, padding = 14.dp) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

// ── Daily bars ───────────────────────────────────────────────────────────────────────────

@Composable
private fun DailyBarsCard(daily: DoubleArray, daysElapsed: Int, isCurrentMonth: Boolean, anim: Float) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Daily spending", style = MaterialTheme.typography.titleLarge)
        Text("each bar is a day this month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        val max = (daily.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val days = daily.size
            val gap = 3.dp.toPx()
            val barW = (size.width - gap * (days - 1)) / days
            for (i in 0 until days) {
                val frac = (daily[i] / max).toFloat() * anim
                val barH = (size.height * frac).coerceAtLeast(if (daily[i] > 0) 3.dp.toPx() else 0f)
                val x = i * (barW + gap)
                val isToday = isCurrentMonth && i == daysElapsed - 1
                drawRoundRect(
                    color = if (isToday) Color(0xFFD8FF6B) else Violet.copy(alpha = if (i < daysElapsed) 0.95f else 0.25f),
                    topLeft = Offset(x, size.height - barH),
                    size = Size(barW, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2, barW / 2),
                )
            }
        }
    }
}

// ── Donut (animated draw-in) ─────────────────────────────────────────────────────────────

@Composable
private fun CategoryDonutCard(slices: List<CategorySlice>, anim: Float, onTap: (CategorySlice) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Where it went", style = MaterialTheme.typography.titleLarge)
        Text("tap a category to drill in", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        val withSpend = slices.filter { it.thisMonth > 0 }
        if (withSpend.isEmpty()) {
            Text("No spends this month yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@GlassCard
        }
        val total = withSpend.sumOf { it.thisMonth }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                Donut(withSpend.map { it.thisMonth }, DonutPalette, anim, Modifier.size(132.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TOTAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatRupees(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                withSpend.take(6).forEachIndexed { i, s ->
                    val pct = (s.thisMonth / total * 100).toInt()
                    Row(Modifier.fillMaxWidth().clickable { onTap(s) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(DonutPalette[i % DonutPalette.size]))
                        Spacer(Modifier.width(8.dp))
                        Text("${s.icon} ${s.label}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                        Text("$pct%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun Donut(values: List<Double>, colors: List<Color>, anim: Float, modifier: Modifier = Modifier) {
    val total = values.sum().coerceAtLeast(0.0001)
    Canvas(modifier) {
        val stroke = size.minDimension * 0.18f
        val d = size.minDimension - stroke
        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        val sweepTotal = 360f * anim
        var start = -90f
        var drawn = 0f
        for (i in values.indices) {
            val full = (values[i] / total * 360.0).toFloat()
            val sweep = (full).coerceAtMost((sweepTotal - drawn).coerceAtLeast(0f))
            if (sweep <= 0f) break
            drawArc(colors[i % colors.size], start, sweep - 3f, false, tl, Size(d, d), style = Stroke(width = stroke, cap = StrokeCap.Round))
            start += full; drawn += full
        }
    }
}

// ── Smart nudges feed ────────────────────────────────────────────────────────────────────

@Composable
private fun NudgesRow(nudges: List<Nudge>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(nudges) { n -> NudgeCard(n) }
    }
}

@Composable
private fun NudgeCard(n: Nudge) {
    val accent = when (n.tone) {
        NudgeTone.WARNING -> MoneyTheme.direction.debit
        NudgeTone.POSITIVE -> MoneyTheme.direction.credit
        NudgeTone.NEUTRAL -> Violet
    }
    GlassCard(Modifier.width(230.dp), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Text(n.emoji, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(10.dp))
            Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
        }
        Spacer(Modifier.height(8.dp))
        Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

// ── Budgets ──────────────────────────────────────────────────────────────────────────────

data class BudgetProgress(val category: Category, val spent: Double, val limit: Double)

@Composable
private fun BudgetsCard(items: List<BudgetProgress>, anim: Float) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Budgets", style = MaterialTheme.typography.titleLarge)
        Text("this month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        items.forEach { b ->
            val ratio = (b.spent / b.limit).coerceIn(0.0, 1.0)
            val over = b.spent > b.limit
            val barColor = if (over) MoneyTheme.direction.debit else Color(b.category.color)
            Column(Modifier.padding(vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${b.category.icon} ${b.category.name}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        "${formatRupees(b.spent)} / ${formatRupees(b.limit)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (over) MoneyTheme.direction.debit else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(fraction = (ratio.toFloat() * anim)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(barColor))
                }
                if (over) {
                    Spacer(Modifier.height(4.dp))
                    Text("Over by ${formatRupees(b.spent - b.limit)}", style = MaterialTheme.typography.labelSmall, color = MoneyTheme.direction.debit)
                }
            }
        }
    }
}

// ── Subscriptions ────────────────────────────────────────────────────────────────────────

@Composable
private fun SubscriptionsCard(subs: List<Subscription>, categoryById: Map<Long, Category>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Subscriptions", style = MaterialTheme.typography.titleLarge)
                Text("recurring payments detected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("~${formatRupees(SubscriptionDetector.monthlyTotal(subs))}/mo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Violet)
        }
        Spacer(Modifier.height(12.dp))
        subs.forEach { s ->
            val cat = s.categoryId?.let { categoryById[it] }
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientAvatar(cat?.icon ?: s.merchant.firstOrNull()?.uppercase() ?: "?", s.merchant.hashCode(), 38.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.merchant, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("${s.occurrences} charges", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatRupees(s.monthlyAmount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── Top merchants ────────────────────────────────────────────────────────────────────────

@Composable
private fun TopMerchantsCard(merchants: List<Pair<String, Double>>, anim: Float, onTap: (Pair<String, Double>) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Top merchants", style = MaterialTheme.typography.titleLarge)
        Text("tap to see transactions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        if (merchants.isEmpty()) {
            Text("No spends this month yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@GlassCard
        }
        val max = merchants.maxOf { it.second }.coerceAtLeast(1.0)
        merchants.forEachIndexed { i, (name, amount) ->
            Column(Modifier.fillMaxWidth().clickable { onTap(name to amount) }.padding(vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${i + 1}.  $name", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(formatRupees(amount), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(fraction = ((amount / max).toFloat() * anim)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Violet))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DrillSheet(drill: Drill, categoryById: Map<Long, Category>, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(drill.title, style = MaterialTheme.typography.titleLarge)
            Text("${drill.txns.size} transactions · ${formatRupees(drill.txns.sumOf { it.amount })}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.fillMaxWidth().height(420.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(drill.txns, key = { it.id }) { t ->
                    val cat = t.categoryId?.let { categoryById[it] }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradientAvatar(cat?.icon ?: t.counterparty.firstOrNull()?.uppercase() ?: "?", t.counterparty.hashCode(), 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("${epochToLocalDate(t.timestamp)} · ${epochToTime(t.timestamp)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("− " + formatRupees(t.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MoneyTheme.direction.debit)
                    }
                }
            }
        }
    }
}
