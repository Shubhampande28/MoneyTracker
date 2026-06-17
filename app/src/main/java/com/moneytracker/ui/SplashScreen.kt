package com.moneytracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneytracker.ui.theme.HeroBrush

/**
 * Zomato-style brand intro shown for ~1.2s on a clean white screen: a rupee "coin" springs in,
 * money emojis bob, and the wordmark fades up — then the host crossfades to the app.
 */
@Composable
fun SplashScreen() {
    val scale = remember { Animatable(0.5f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoAlpha.animateTo(1f, tween(220))
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(Unit) {
        textAlpha.animateTo(1f, tween(500, delayMillis = 350))
    }

    // Gentle infinite bob for the floating coin emojis.
    val bob = rememberInfiniteTransition(label = "bob")
    val bobY by bob.animateFloat(
        initialValue = 0f, targetValue = -10f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearOutSlowInEasing), RepeatMode.Reverse),
        label = "bobY",
    )

    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Floating money emojis above the logo.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("🪙", fontSize = 24.sp, modifier = Modifier.offset(y = bobY.dp).alpha(logoAlpha.value))
                Text("💰", fontSize = 28.sp, modifier = Modifier.offset(y = (-bobY).dp).alpha(logoAlpha.value))
                Text("🪙", fontSize = 24.sp, modifier = Modifier.offset(y = bobY.dp).alpha(logoAlpha.value))
            }
            Spacer(Modifier.height(22.dp))

            // The ₹ coin.
            Box(
                Modifier
                    .size(108.dp)
                    .scale(scale.value)
                    .alpha(logoAlpha.value)
                    .clip(CircleShape)
                    .background(HeroBrush),
                contentAlignment = Alignment.Center,
            ) {
                Text("₹", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Black)
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "MoneyTracker",
                color = Color(0xFF15131F),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.alpha(textAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "private · on-device · effortless",
                color = Color(0xFF6A6780),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.alpha(textAlpha.value),
            )
        }
    }
}
