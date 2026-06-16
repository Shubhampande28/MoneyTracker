package com.moneytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.moneytracker.data.ThemeMode

/** Debit/credit accent colors that adapt to light vs dark for legibility. */
data class DirectionColors(val debit: Color, val credit: Color)

val LocalDirectionColors = staticCompositionLocalOf { DirectionColors(DebitRed, CreditGreen) }

/** Convenience accessor: `MoneyTheme.direction.debit` etc. */
object MoneyTheme {
    val direction: DirectionColors
        @Composable get() = LocalDirectionColors.current
}

private val DarkColors = darkColorScheme(
    primary = Violet,
    onPrimary = Ink,
    secondary = Lime,
    onSecondary = Ink,
    tertiary = Gold,
    background = Ink,
    onBackground = TextPrimary,
    surface = InkElevated,
    onSurface = TextPrimary,
    surfaceVariant = InkVariant,
    onSurfaceVariant = TextSecondary,
    outline = Hairline,
    error = DebitRed,
)

private val LightColors = lightColorScheme(
    primary = VioletDeep,
    onPrimary = Color.White,
    secondary = Color(0xFF6B7F1E),
    onSecondary = Color.White,
    tertiary = Gold,
    background = Paper,
    onBackground = TextPrimaryLight,
    surface = PaperElevated,
    onSurface = TextPrimaryLight,
    surfaceVariant = PaperVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = HairlineLight,
    error = DebitRedLight,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun MoneyTrackerTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    val direction = if (dark) {
        DirectionColors(DebitRed, CreditGreen)
    } else {
        DirectionColors(DebitRedLight, CreditGreenLight)
    }
    CompositionLocalProvider(LocalDirectionColors provides direction) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
