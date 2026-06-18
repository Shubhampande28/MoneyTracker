package com.moneytracker.ui.home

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import com.moneytracker.ui.components.GlassCard
import com.moneytracker.ui.components.GradientAvatar
import com.moneytracker.ui.epochToLocalDate
import com.moneytracker.ui.epochToTime
import com.moneytracker.ui.formatRupees
import com.moneytracker.ui.theme.FlowChartPalette
import com.moneytracker.ui.theme.HeroBrush
import com.moneytracker.ui.theme.MoneyTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun HomeScreen(onSeeTransactions: () -> Unit = {}, onProfile: () -> Unit = {}, vm: HomeViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    val categories by vm.categories.collectAsState()
    val userName by vm.userName.collectAsState()
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    var skipNamePrompt by remember { mutableStateOf(false) }

    val month = remember { YearMonth.now() }
    val monthTxns = remember(transactions) { transactions.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == month } }
    val prevTxns = remember(transactions) { transactions.filter { YearMonth.from(epochToLocalDate(it.timestamp)) == month.minusMonths(1) } }
    val monthSpend = monthTxns.filter { it.direction == Direction.DEBIT }.sumOf { it.amount }
    val monthIncome = monthTxns.filter { it.direction == Direction.CREDIT }.sumOf { it.amount }
    val prevSpend = prevTxns.filter { it.direction == Direction.DEBIT }.sumOf { it.amount }

    val daysInMonth = month.lengthOfMonth()
    val daily = remember(monthTxns) {
        DoubleArray(daysInMonth).also { arr -> monthTxns.filter { it.direction == Direction.DEBIT }.forEach { arr[epochToLocalDate(it.timestamp).dayOfMonth - 1] += it.amount } }
    }
    val cumulative = remember(daily) { DoubleArray(daysInMonth).also { var s = 0.0; for (i in daily.indices) { s += daily[i]; it[i] = s } } }
    val today = if (month == YearMonth.now()) LocalDate.now().dayOfMonth else daysInMonth

    val cats = remember(monthTxns, categoryById) {
        monthTxns.filter { it.direction == Direction.DEBIT }.groupBy { it.categoryId }
            .map { (id, l) -> id?.let { categoryById[it] } to l.sumOf { t -> t.amount } }
            .sortedByDescending { it.second }
    }
    val recent = remember(transactions) { transactions.sortedByDescending { it.timestamp }.take(4) }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(12.dp))
        TopBar(userName.orEmpty(), onProfile)
        Spacer(Modifier.height(18.dp))

        HeroCard(monthSpend, monthIncome, prevSpend, onSeeTransactions)
        Spacer(Modifier.height(20.dp))

        if (cats.any { it.second > 0 }) {
            SectionHeader("Spending", "View all", onSeeTransactions)
            Spacer(Modifier.height(12.dp))
            CategoryCircles(cats.filter { it.second > 0 })
            Spacer(Modifier.height(20.dp))
        }

        SpendingCurveCard(cumulative, daysInMonth, today, monthSpend)
        Spacer(Modifier.height(20.dp))

        if (recent.isNotEmpty()) {
            SectionHeader("Recent activity", "View all", onSeeTransactions)
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                recent.forEachIndexed { i, t ->
                    RecentRow(t, t.categoryId?.let { categoryById[it] })
                    if (i < recent.lastIndex) { Spacer(Modifier.height(12.dp)); HairRule(); Spacer(Modifier.height(12.dp)) }
                }
            }
        } else EmptyHome()
        Spacer(Modifier.height(120.dp))
    }

    if (userName == "" && !skipNamePrompt) {
        NameDialog(onSave = { vm.setName(it) }, onDismiss = { skipNamePrompt = true })
    }
}

@Composable
private fun TopBar(name: String, onProfile: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(greeting(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name.ifBlank { "Welcome 👋" }, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(HeroBrush).clickable(onClick = onProfile),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.firstOrNull()?.uppercase() ?: "🙂", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun greeting(): String {
    val h = LocalTime.now().hour
    return when (h) { in 5..11 -> "Good morning ☀️"; in 12..16 -> "Good afternoon 👋"; in 17..21 -> "Good evening 🌙"; else -> "Hello 👋" }
}

@Composable
private fun NameDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What should we call you?") },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = text, onValueChange = { text = it.take(24) },
                label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = text.isNotBlank(), onClick = { onSave(text.trim()) }) { Text("Save") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Later") } },
    )
}

@Composable
private fun SectionHeader(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onAction))
    }
}

@Composable
private fun HeroCard(spend: Double, income: Double, prevSpend: Double, onClick: () -> Unit) {
    val animated by animateFloatAsState(spend.toFloat(), tween(900), label = "amt")
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(HeroBrush).clickable(onClick = onClick)) {
        // decorative depth circles
        Box(Modifier.align(Alignment.TopEnd).offset(x = 30.dp, y = (-46).dp).size(150.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)))
        Box(Modifier.align(Alignment.BottomStart).offset(x = (-30).dp, y = 40.dp).size(120.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.06f)))
        Column(Modifier.fillMaxWidth().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SPENT THIS MONTH", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
                if (prevSpend > 0) {
                    val delta = ((spend - prevSpend) / prevSpend * 100).roundToInt()
                    Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text((if (delta >= 0) "▲ " else "▼ ") + "${abs(delta)}% vs last", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(formatRupees(animated.toDouble()), style = MaterialTheme.typography.displayLarge, color = Color.White)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.22f)))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("↓ ${formatRupees(income)} received", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.95f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("View transactions", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun CategoryCircles(cats: List<Pair<Category?, Double>>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(cats.take(8)) { (cat, amount) ->
            val color = cat?.let { Color(it.color) } ?: FlowChartPalette[0]
            Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(62.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Text(cat?.icon ?: "•", style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(cat?.name ?: "Other", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text(formatRupees(amount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun SpendingCurveCard(cumulative: DoubleArray, daysInMonth: Int, today: Int, monthSpend: Double) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(cumulative.size, monthSpend) { anim.snapTo(0f); anim.animateTo(1f, tween(1100)) }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column {
                Text("Spending trend", style = MaterialTheme.typography.titleMedium)
                Text("how it adds up this month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formatRupees(monthSpend), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(18.dp))
        val accent = MaterialTheme.colorScheme.primary
        val grid = MaterialTheme.colorScheme.outline
        val max = (cumulative.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            for (g in 0..3) {
                val y = size.height * g / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            val n = today.coerceAtLeast(2)
            fun pt(i: Int) = Offset(size.width * i / (n - 1).toFloat(), size.height - (cumulative.getOrElse(i) { 0.0 } / max * (size.height * 0.92f)).toFloat())
            val visible = (n * anim.value).toInt().coerceIn(2, n)
            val pts = (0 until visible).map { pt(it) }
            val line = smoothPath(pts)
            val fill = Path().apply { addPath(line); lineTo(pts.last().x, size.height); lineTo(0f, size.height); close() }
            drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0f))))
            drawPath(line, accent, style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round))
            val end = pts.last()
            drawCircle(Color.White, radius = 7.dp.toPx(), center = end)
            drawCircle(accent, radius = 4.5.dp.toPx(), center = end)
        }
    }
}

private fun smoothPath(p: List<Offset>): Path {
    val path = Path()
    if (p.isEmpty()) return path
    path.moveTo(p[0].x, p[0].y)
    for (i in 0 until p.size - 1) {
        val p0 = p[max(0, i - 1)]; val p1 = p[i]; val p2 = p[i + 1]; val p3 = p[min(p.size - 1, i + 2)]
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}

@Composable
private fun RecentRow(t: TransactionEntity, cat: Category?) {
    val debit = t.direction == Direction.DEBIT
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        GradientAvatar(cat?.icon ?: t.counterparty.firstOrNull()?.uppercase() ?: "?", t.counterparty.hashCode(), 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.counterparty.ifBlank { "Unknown" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text((cat?.name ?: "Uncategorized") + " · " + epochToTime(t.timestamp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text((if (debit) "−" else "+") + formatRupees(t.amount), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = if (debit) MoneyTheme.direction.debit else MoneyTheme.direction.credit)
    }
}

@Composable
private fun HairRule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
}

@Composable
private fun EmptyHome() {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("No spending yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("Make a UPI payment and FlowMoney will capture it automatically.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
