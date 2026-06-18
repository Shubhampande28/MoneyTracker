package com.moneytracker.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * ── FlowMoney · clean white standard look ────────────────────────────────────────────────
 * Light, white, familiar — like Paytm / MakeMyTrip. White cards, one clean blue accent,
 * standard typography. No dark canvas, no fancy gradients.
 */

// Canvas / surfaces
val FlowBg = Color(0xFFFAFBFC)          // near-white, clean (Zomato-like)
val FlowBg2 = Color(0xFFFFFFFF)
val FlowSurface = Color(0xFFFFFFFF)     // white cards
val FlowSurfaceHi = Color(0xFFF1F3F6)   // chips / secondary
val FlowHairline = Color(0xFFEAECF0)    // soft light borders

// Brand + semantics
val FlowPrimary = Color(0xFF1A73E8)     // clean standard blue
val FlowPrimaryDim = Color(0xFF1557C7)
val FlowSuccess = Color(0xFF1A9E5F)
val FlowWarning = Color(0xFFF59E0B)
val FlowExpense = Color(0xFFE23744)     // Zomato-ish rich red
val FlowIncome = Color(0xFF1A9E5F)

// Text — strong, high-contrast (richness comes from near-black + weight)
val FlowText = Color(0xFF0D1117)
val FlowTextDim = Color(0xFF5A6472)
val FlowTextFaint = Color(0xFF98A0AD)

// Blue "summary card" gradient (very subtle — reads as a clean solid blue card)
val GradA = Color(0xFF2B7DF0)
val GradB = Color(0xFF1A73E8)
val GradC = Color(0xFF1763CE)

/** Calm, standard category/chart palette (not neon). */
val FlowChartPalette = listOf(
    Color(0xFF1A73E8),
    Color(0xFF0EA5A5),
    Color(0xFFF59E0B),
    Color(0xFFE5484D),
    Color(0xFF6366F1),
    Color(0xFF10B981),
    Color(0xFFEC4899),
    Color(0xFF64748B),
)

/** Soft tints for avatars (light pastels with a dark glyph). */
val AvatarTints = listOf(
    Color(0xFFE3EEFD), Color(0xFFD9F2F0), Color(0xFFFDF0DA), Color(0xFFFBE0E1),
    Color(0xFFE6E7FB), Color(0xFFDDF3EA), Color(0xFFFBE2EF), Color(0xFFE9ECF1),
)
