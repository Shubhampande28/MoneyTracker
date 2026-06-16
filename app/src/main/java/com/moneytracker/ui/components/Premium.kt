package com.moneytracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.moneytracker.ui.theme.GlassSheen
import com.moneytracker.ui.theme.HeroBrush
import com.moneytracker.ui.theme.avatarBrush

/** Glassmorphism card: translucent raised surface, hairline edge, soft depth, 24px radius. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    radius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 10.dp,
    ) {
        Box(Modifier.background(GlassSheen)) {
            Column(Modifier.padding(padding), content = content)
        }
    }
}

/** Vivid gradient avatar with an emoji or initial. */
@Composable
fun GradientAvatar(symbol: String, seed: Int, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(avatarBrush(seed)),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

/** Full-bleed gradient hero container (the Home spend card). */
@Composable
fun GradientHero(
    modifier: Modifier = Modifier,
    brush: Brush = HeroBrush,
    radius: Dp = 28.dp,
    padding: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(brush)) {
        Box(Modifier.fillMaxWidth().background(GlassSheen)) {
            Column(Modifier.fillMaxWidth().padding(padding), content = content)
        }
    }
}
