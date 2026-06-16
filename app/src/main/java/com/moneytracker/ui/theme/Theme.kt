package com.moneytracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneytracker.data.ThemeMode

/** Expense/income accent colors (FlowMoney is dark-first, single set). */
data class DirectionColors(val debit: Color, val credit: Color)

val LocalDirectionColors = staticCompositionLocalOf { DirectionColors(FlowExpense, FlowIncome) }

object MoneyTheme {
    val direction: DirectionColors
        @Composable get() = LocalDirectionColors.current
}

private val FlowColors = darkColorScheme(
    primary = FlowPrimary,
    onPrimary = Color.White,
    secondary = FlowIncome,
    onSecondary = Color(0xFF062B25),
    tertiary = FlowWarning,
    background = FlowBg,
    onBackground = FlowText,
    surface = FlowSurface,
    onSurface = FlowText,
    surfaceVariant = FlowSurfaceHi,
    onSurfaceVariant = FlowTextDim,
    outline = FlowHairline,
    outlineVariant = FlowHairline,
    error = FlowExpense,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MoneyTrackerTheme(
    themeMode: ThemeMode = ThemeMode.DARK, // FlowMoney is dark-first
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDirectionColors provides DirectionColors(FlowExpense, FlowIncome)) {
        MaterialTheme(
            colorScheme = FlowColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
