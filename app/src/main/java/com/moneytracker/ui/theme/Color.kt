package com.moneytracker.ui.theme

import androidx.compose.ui.graphics.Color

/*
 * ── MoneyTracker color system ────────────────────────────────────────────────────────────
 * Intent: a calm, premium fintech feel where MONEY is the hero and the UI stays out of the way.
 *
 *   Brand      Violet (#7C5CFF)   trust + modern; used for the gradient hero, splash coin,
 *                                 primary actions, and the selected nav pill.
 *   Spend      Coral-red          debits — warm, attention-getting but not alarming.
 *   Income     Green              credits — universally "money in".
 *   Highlight  Lime               positive nudges ("₹X less than last week 👏").
 *   Reward     Gold               premium/celebratory accents.
 *   Neutrals   Ink (dark) /       near-black & paper-white canvases so colored data pops.
 *              Paper (light)
 *
 * Semantics (debit/credit) are theme-aware (see Theme.kt → DirectionColors) so they stay legible
 * on both the dark and light canvases. Category colors are a distinct, evenly-spaced hue set.
 */

// ── Deep-dark (default) palette ──────────────────────────────────────────────────────────
val Ink = Color(0xFF0A0A0F)          // app background, near-black
val InkElevated = Color(0xFF141320)  // cards / elevated surfaces
val InkVariant = Color(0xFF1E1C2E)   // chips / secondary surfaces
val Hairline = Color(0xFF2A2740)     // subtle borders / dividers

val TextPrimary = Color(0xFFF4F3FB)
val TextSecondary = Color(0xFF9D9AB8)

// Accents
val Violet = Color(0xFF8A7CFF)
val VioletDeep = Color(0xFF5B45E0)
val Indigo = Color(0xFF3B2FB0)
val Lime = Color(0xFFD8FF6B)         // highlight / "good" accent
val Gold = Color(0xFFE9C46A)

// Direction semantics (neon-soft so they pop on black)
val DebitRed = Color(0xFFFF6B8A)
val CreditGreen = Color(0xFF53E0A3)

// ── Light theme tokens ───────────────────────────────────────────────────────────────────
val Paper = Color(0xFFF6F5FB)        // app background
val PaperElevated = Color(0xFFFFFFFF) // cards
val PaperVariant = Color(0xFFEDEBF6) // chips / secondary
val HairlineLight = Color(0xFFE3E0EF)
val TextPrimaryLight = Color(0xFF15131F)
val TextSecondaryLight = Color(0xFF6A6780)
val DebitRedLight = Color(0xFFD6315A)
val CreditGreenLight = Color(0xFF12925E)

// Gradient stops, used to build brushes in Gradients.kt
val GradientStart = Color(0xFF7C5CFF)
val GradientMid = Color(0xFF5B45E0)
val GradientEnd = Color(0xFF2B2058)
