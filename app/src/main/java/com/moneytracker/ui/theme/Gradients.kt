package com.moneytracker.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Diagonal violet→indigo gradient used for hero/balance cards. */
val HeroBrush: Brush = Brush.linearGradient(
    colors = listOf(GradientStart, GradientMid, GradientEnd),
    start = Offset(0f, 0f),
    end = Offset(900f, 1100f),
)

/** Subtle top-to-bottom darkening overlay so text stays legible on gradients. */
val ScrimBrush: Brush = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color(0x33000000)),
)

/** Soft accent gradient for the lime "good news" highlights. */
val LimeBrush: Brush = Brush.linearGradient(listOf(Lime, Color(0xFF9FE65A)))

fun avatarBrush(seed: Int): Brush {
    val palettes = listOf(
        listOf(Color(0xFF7C5CFF), Color(0xFF3B2FB0)),
        listOf(Color(0xFF53E0A3), Color(0xFF1E7F5C)),
        listOf(Color(0xFFFF6B8A), Color(0xFFB03052)),
        listOf(Color(0xFFE9C46A), Color(0xFFB07D29)),
        listOf(Color(0xFF5AC8FA), Color(0xFF2A6FB0)),
        listOf(Color(0xFFD8FF6B), Color(0xFF8FB52E)),
    )
    val p = palettes[Math.floorMod(seed, palettes.size)]
    return Brush.linearGradient(p)
}
