package com.josywtf.hifi

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

object HifiColors {
    val Base = Color(0xFF111214)
    val Panel = Color(0xE51A1A1D)
    val Tile = Color(0xCC222225)
    val Accent = Color(0xFFB58B90)
    val Selected = Color(0xFF563A40)
    val Text = Color(0xFFE9E5E5)
    val Secondary = Color(0xFFB1AAAC)
}
val TileShape = RoundedCornerShape(18.dp)
val PlayerShape = RoundedCornerShape(24.dp)

@Composable
fun HifiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = HifiColors.Accent, onPrimary = HifiColors.Base,
        primaryContainer = HifiColors.Selected, onPrimaryContainer = HifiColors.Text,
        background = HifiColors.Base, onBackground = HifiColors.Text,
        surface = HifiColors.Panel, onSurface = HifiColors.Text,
        surfaceVariant = HifiColors.Tile, onSurfaceVariant = HifiColors.Secondary,
        outline = HifiColors.Secondary.copy(alpha = .35f)
    ), content = content)
}

@Composable
fun LivingBackground(modifier: Modifier = Modifier) {
    val phase = rememberInfiniteTransition(label = "ambient").animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(42000, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        drawRect(HifiColors.Base)
        val t = phase.value
        val r = size.maxDimension
        drawRect(Brush.radialGradient(listOf(Color(0xFF35232A), Color.Transparent),
            center = Offset(size.width * (.3f + .2f * sin(t)), size.height * (.25f + .12f * cos(t))),
            radius = r * .78f))
        drawRect(Brush.radialGradient(listOf(Color(0xFF25282C), Color.Transparent),
            center = Offset(size.width * (.75f + .15f * cos(t)), size.height * (.8f + .1f * sin(t))),
            radius = r * .65f))
    }
}
