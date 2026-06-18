package com.moneytracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneytracker.data.ThemeMode

/** Expense/income accent colors. */
data class DirectionColors(val debit: Color, val credit: Color)

val LocalDirectionColors = staticCompositionLocalOf { DirectionColors(FlowExpense, FlowIncome) }

object MoneyTheme {
    val direction: DirectionColors
        @Composable get() = LocalDirectionColors.current
}

private val FlowColors = lightColorScheme(
    primary = FlowPrimary,
    onPrimary = Color.White,
    secondary = FlowPrimary,
    onSecondary = Color.White,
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
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun MoneyTrackerTheme(
    @Suppress("UNUSED_PARAMETER") themeMode: ThemeMode = ThemeMode.LIGHT,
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
