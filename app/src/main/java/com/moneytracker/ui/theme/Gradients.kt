package com.moneytracker.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Electric-violet hero gradient used on the Home spend card. */
val HeroBrush: Brush = Brush.linearGradient(
    colors = listOf(GradA, GradB, GradC),
    start = Offset(0f, 0f),
    end = Offset(1000f, 760f),
)

/** Subtle top sheen for glass surfaces. */
val GlassSheen: Brush = Brush.verticalGradient(
    colors = listOf(Color(0x14FFFFFF), Color(0x00FFFFFF)),
)

/** A deterministic 2-stop gradient for an avatar, seeded by the merchant. */
fun avatarBrush(seed: Int): Brush {
    val pairs = listOf(
        listOf(Color(0xFF6C5CE7), Color(0xFF8B5CF6)),
        listOf(Color(0xFF00BFA5), Color(0xFF22D3EE)),
        listOf(Color(0xFFFFB300), Color(0xFFFF7A45)),
        listOf(Color(0xFFFF5252), Color(0xFFEC4899)),
        listOf(Color(0xFF34D399), Color(0xFF00BFA5)),
        listOf(Color(0xFFA78BFA), Color(0xFF6C5CE7)),
    )
    return Brush.linearGradient(pairs[Math.floorMod(seed, pairs.size)])
}
