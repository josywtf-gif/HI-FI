package com.josywtf.hifi

import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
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
    val Base = Color(0xFF101416)
    val Panel = Color(0xFF1B2226)
    val Tile = Color(0xE51D2428)
    val Accent = Color(0xFFA8BDB1)
    val Selected = Color(0xFF32443E)
    val Text = Color(0xFFF0F3F2)
    val Secondary = Color(0xFFB0B9BC)
    val Muted = Color(0xFF879498)
    val TabTrack = Color(0xFF1D262A)
    val Artwork = Color(0xFF2B383A)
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
        outline = HifiColors.Muted.copy(alpha = .45f)
    )) {
        CompositionLocalProvider(LocalContentColor provides HifiColors.Text) {
            content()
        }
    }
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
        drawRect(Brush.radialGradient(listOf(Color(0xFF263B38), Color.Transparent),
            center = Offset(size.width * (.3f + .2f * sin(t)), size.height * (.25f + .12f * cos(t))),
            radius = r * .78f))
        drawRect(Brush.radialGradient(listOf(Color(0xFF253139), Color.Transparent),
            center = Offset(size.width * (.75f + .15f * cos(t)), size.height * (.8f + .1f * sin(t))),
            radius = r * .65f))
    }
}

/** A single indicator follows the pager's actual scroll position, including finger drags. */
@Composable
fun BubbleTabs(tabs: List<String>, pager: PagerState, onSelect: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(CircleShape).background(HifiColors.TabTrack.copy(alpha = .48f)).padding(4.dp)
            .selectableGroup()
    ) {
        val tabWidth = maxWidth / tabs.size
        Box(
            Modifier
                .offset {
                    val page = (pager.currentPage + pager.currentPageOffsetFraction)
                        .coerceIn(0f, tabs.lastIndex.toFloat())
                    IntOffset((tabWidth.toPx() * page).roundToInt(), 0)
                }
                .width(tabWidth).height(42.dp)
                .clip(CircleShape).background(HifiColors.Selected)
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, name ->
                val selected = pager.currentPage == index
                val color by animateColorAsState(
                    if (selected) HifiColors.Text else HifiColors.Secondary,
                    animationSpec = tween(130), label = "tab text"
                )
                Box(
                    Modifier.weight(1f).height(42.dp).clip(CircleShape)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, color = color, style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Mirrored translucent edge protection; scroll content remains visible behind it. */
fun Modifier.edgeScrim(top: Boolean): Modifier {
    val dark = HifiColors.Base.copy(alpha = .92f)
    val mid = HifiColors.Base.copy(alpha = .65f)
    val clear = HifiColors.Base.copy(alpha = 0f)
    return background(if (top) Brush.verticalGradient(0f to dark, .70f to mid, 1f to clear)
        else Brush.verticalGradient(0f to clear, .30f to mid, 1f to dark))
}
