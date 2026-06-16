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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.MoneyTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

private data class Drill(val title: String, val txns: List<TransactionEntity>)
data class CategorySlice(val categoryId: Long?, val label: String, val icon: String, val color: Long, val thisMonth: Double, val lastMonth: Double)
data class BudgetProgress(val category: Category, val spent: Double, val limit: Double)

@Composable
fun InsightsScreen(modifier: Modifier = Modifier, vm: InsightsViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val budgets by vm.budgets.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    var month by remember { mutableStateOf(YearMonth.now()) }
    var drill by remember { mutableStateOf<Drill?>(null) }

    fun inMonth(t: TransactionEntity, m: YearMonth) = YearMonth.from(epochToLocalDate(t.timestamp)) == m
    val monthDebits = remember(transactions, month) { transactions.filter { it.direction == Direction.DEBIT && inMonth(it, month) } }
    val prevDebits = remember(transactions, month) { transactions.filter { it.direction == Direction.DEBIT && inMonth(it, month.minusMonths(1)) } }
    val monthSpend = monthDebits.sumOf { it.amount }
    val prevSpend = prevDebits.sumOf { it.amount }

    val daysInMonth = month.lengthOfMonth()
    val dailySpend = remember(monthDebits, month) {
        DoubleArray(daysInMonth).also { arr -> monthDebits.forEach { arr[epochToLocalDate(it.timestamp).dayOfMonth - 1] += it.amount } }
    }
    val isCurrentMonth = month == YearMonth.now()
    val daysElapsed = if (isCurrentMonth) LocalDate.now().dayOfMonth else daysInMonth
    val avgPerDay = if (daysElapsed > 0) monthSpend / daysElapsed else 0.0
    val biggest = monthDebits.maxOfOrNull { it.amount } ?: 0.0

    val topMerchants = remember(monthDebits) {
        monthDebits.groupBy { it.counterparty.ifBlank { "Unknown" } }.map { (n, l) -> n to l.sumOf { it.amount } }.sortedByDescending { it.second }.take(5)
    }
    val slices = remember(monthDebits, prevDebits, categoryById) {
        val tc = monthDebits.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amount } }
        val pc = prevDebits.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amount } }
        (tc.keys + pc.keys).map { id ->
            val c = id?.let { categoryById[it] }
            CategorySlice(id, c?.name ?: "Uncategorized", c?.icon ?: "•", c?.color ?: 0xFF9AA0AB, tc[id] ?: 0.0, pc[id] ?: 0.0)
        }.sortedByDescending { it.thisMonth }
    }
    val allDebits = remember(transactions) { transactions.filter { it.direction == Direction.DEBIT } }
    val subscriptions = remember(allDebits) { SubscriptionDetector.detect(allDebits) }
    val nudges = remember(transactions, categories, budgets, subscriptions) {
        NudgeEngine.nudges(LocalDate.now(), transactions, categories, budgets, subscriptions)
    }
    val budgetProgress = remember(budgets, monthDebits, categoryById) {
        budgets.mapNotNull { b -> categoryById[b.categoryId]?.let { c -> BudgetProgress(c, monthDebits.filter { it.categoryId == b.categoryId }.sumOf { it.amount }, b.monthlyLimit) } }
            .sortedByDescending { it.spent / it.limit }
    }

    val anim = remember { Animatable(0f) }
    LaunchedEffect(month, monthDebits.size) { anim.snapTo(0f); anim.animateTo(1f, tween(800)) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Hero(month, monthSpend, prevSpend, { month = month.minusMonths(1) }, { month = month.plusMonths(1) })
        if (nudges.isNotEmpty()) NudgesRow(nudges)
        StatsCard(avgPerDay, biggest, monthDebits.size)
        DailyBarsCard(dailySpend, daysElapsed, isCurrentMonth, anim.value)
        if (slices.any { it.thisMonth > 0 }) CategoriesCard(slices.filter { it.thisMonth > 0 }, anim.value) { drill = Drill(it.label, monthDebits.filter { t -> t.categoryId == it.categoryId }) }
        if (budgetProgress.isNotEmpty()) BudgetsCard(budgetProgress, anim.value)
        if (subscriptions.isNotEmpty()) SubscriptionsCard(subscriptions, categoryById)
        if (topMerchants.isNotEmpty()) TopMerchantsCard(topMerchants, anim.value) { (n, _) -> drill = Drill(n, monthDebits.filter { it.counterparty.ifBlank { "Unknown" } == n }) }
        Spacer(Modifier.height(8.dp))
    }

    drill?.let { d -> DrillSheet(d, categoryById) { drill = null } }
}

@Composable
private fun Hero(month: YearMonth, spend: Double, prevSpend: Double, onPrev: () -> Unit, onNext: () -> Unit) {
    val shown by animateFloatAsState(spend.toFloat(), tween(650), label = "spend")
    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SPENT IN ${month.format(monthFmt).uppercase()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prev", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(2.dp))
        Text(formatRupees(shown.toDouble()), style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        val delta = spend - prevSpend
        val (txt, color) = when {
            prevSpend == 0.0 -> "First month of tracking" to MaterialTheme.colorScheme.onSurfaceVariant
            delta > 0 -> "▲ ${formatRupees(abs(delta))} more than last month" to MaterialTheme.colorScheme.onSurfaceVariant
            delta < 0 -> "▼ ${formatRupees(abs(delta))} less than last month" to MoneyTheme.direction.credit
            else -> "Same as last month" to MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(txt, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun NudgesRow(nudges: List<Nudge>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(nudges) { n ->
            GlassCard(Modifier.width(220.dp), padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.emoji, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    val dot = when (n.tone) { NudgeTone.WARNING -> MaterialTheme.colorScheme.error; NudgeTone.POSITIVE -> MoneyTheme.direction.credit; else -> MaterialTheme.colorScheme.primary }
                    Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
                }
                Spacer(Modifier.height(8.dp))
                Text(n.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Spacer(Modifier.height(2.dp))
                Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

@Composable
private fun StatsCard(avgPerDay: Double, biggest: Double, count: Int) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stat("Avg / day", formatRupees(avgPerDay))
            Divider()
            Stat("Biggest", formatRupees(biggest))
            Divider()
            Stat("Payments", count.toString())
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.width(1.dp).height(34.dp).background(MaterialTheme.colorScheme.outline))
}

@Composable
private fun DailyBarsCard(daily: DoubleArray, daysElapsed: Int, isCurrentMonth: Boolean, anim: Float) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Daily spending", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        val max = (daily.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val accent = MaterialTheme.colorScheme.primary
        val faint = MaterialTheme.colorScheme.surfaceVariant
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val days = daily.size
            val gap = 3.dp.toPx()
            val barW = (size.width - gap * (days - 1)) / days
            for (i in 0 until days) {
                val frac = (daily[i] / max).toFloat() * anim
                val barH = (size.height * frac).coerceAtLeast(if (daily[i] > 0) 4.dp.toPx() else 2.dp.toPx())
                val x = i * (barW + gap)
                val active = i < daysElapsed
                drawRoundRect(
                    color = if (daily[i] > 0 && active) accent else faint,
                    topLeft = Offset(x, size.height - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2, barW / 2),
                )
            }
        }
    }
}

@Composable
private fun CategoriesCard(slices: List<CategorySlice>, anim: Float, onTap: (CategorySlice) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Where it went", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        val total = slices.sumOf { it.thisMonth }
        slices.forEach { s ->
            val pct = (s.thisMonth / total)
            Column(Modifier.fillMaxWidth().clickable { onTap(s) }.padding(vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(s.color)))
                    Spacer(Modifier.width(10.dp))
                    Text("${s.icon} ${s.label}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(formatRupees(s.thisMonth), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(fraction = (pct.toFloat() * anim)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(s.color)))
                }
            }
        }
    }
}

@Composable
private fun BudgetsCard(items: List<BudgetProgress>, anim: Float) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Budgets", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        items.forEach { b ->
            val ratio = (b.spent / b.limit).coerceIn(0.0, 1.0)
            val over = b.spent > b.limit
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${b.category.icon} ${b.category.name}", style = MaterialTheme.typography.bodyLarge)
                    Text("${formatRupees(b.spent)} / ${formatRupees(b.limit)}", style = MaterialTheme.typography.labelLarge, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(fraction = (ratio.toFloat() * anim)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary))
                }
                if (over) { Spacer(Modifier.height(4.dp)); Text("Over by ${formatRupees(b.spent - b.limit)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun SubscriptionsCard(subs: List<Subscription>, categoryById: Map<Long, Category>) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Subscriptions", style = MaterialTheme.typography.titleMedium)
            Text("~${formatRupees(SubscriptionDetector.monthlyTotal(subs))}/mo", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(8.dp))
        subs.forEach { s ->
            val cat = s.categoryId?.let { categoryById[it] }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientAvatar(cat?.icon ?: s.merchant.firstOrNull()?.uppercase() ?: "?", s.merchant.hashCode(), 38.dp)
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

@Composable
private fun TopMerchantsCard(merchants: List<Pair<String, Double>>, anim: Float, onTap: (Pair<String, Double>) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Top merchants", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        val max = merchants.maxOf { it.second }.coerceAtLeast(1.0)
        merchants.forEach { (name, amount) ->
            Column(Modifier.fillMaxWidth().clickable { onTap(name to amount) }.padding(vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(formatRupees(amount), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(fraction = ((amount / max).toFloat() * anim)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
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
            Text("${drill.txns.size} payments · ${formatRupees(drill.txns.sumOf { it.amount })}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                items(drill.txns, key = { it.id }) { t ->
                    val cat = t.categoryId?.let { categoryById[it] }
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradientAvatar(cat?.icon ?: t.counterparty.firstOrNull()?.uppercase() ?: "?", t.counterparty.hashCode(), 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text("${epochToLocalDate(t.timestamp)} · ${epochToTime(t.timestamp)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("−" + formatRupees(t.amount), style = MaterialTheme.typography.titleMedium, color = MoneyTheme.direction.debit)
                    }
                }
            }
        }
    }
}
