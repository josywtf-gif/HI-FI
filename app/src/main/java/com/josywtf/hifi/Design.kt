package com.josywtf.hifi

import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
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

data class HifiPalette(
    val base: Color, val panel: Color, val tile: Color, val accent: Color,
    val selected: Color, val text: Color, val secondary: Color, val muted: Color,
    val tabTrack: Color, val artwork: Color, val glow1: Color, val glow2: Color,
    val onAccent: Color, val light: Boolean = false
)

fun paletteFor(theme: ThemeChoice): HifiPalette = when (theme) {
    ThemeChoice.SAGE -> HifiPalette(Color(0xFF101416), Color(0xFF1B2226), Color(0xE51D2428), Color(0xFFA8BDB1), Color(0xFF32443E), Color(0xFFF0F3F2), Color(0xFFB0B9BC), Color(0xFF9BA7AA), Color(0xFF1D262A), Color(0xFF2B383A), Color(0xFF263B38), Color(0xFF253139), Color(0xFF101416))
    ThemeChoice.DARK -> HifiPalette(Color(0xFF111113), Color(0xFF202023), Color(0xE5232326), Color(0xFFC8C8CE), Color(0xFF39393F), Color(0xFFF3F3F5), Color(0xFFBDBDC4), Color(0xFFA5A5AD), Color(0xFF252529), Color(0xFF333338), Color(0xFF303035), Color(0xFF242429), Color(0xFF111113))
    ThemeChoice.LIGHT -> HifiPalette(Color(0xFFF4F4F6), Color(0xFFFFFFFF), Color(0xEDFDFDFE), Color(0xFF48556B), Color(0xFFDCE3EE), Color(0xFF19212C), Color(0xFF46515F), Color(0xFF576475), Color(0xFFE2E6ED), Color(0xFFDDE4ED), Color(0xFFDCE5F2), Color(0xFFE8E1ED), Color(0xFFFFFFFF), true)
    ThemeChoice.RED -> HifiPalette(Color(0xFF181214), Color(0xFF261D21), Color(0xE52B2025), Color(0xFFD8A3A6), Color(0xFF563338), Color(0xFFF8EFF1), Color(0xFFC6B2B7), Color(0xFFB49DA3), Color(0xFF302327), Color(0xFF432D33), Color(0xFF48252D), Color(0xFF33252D), Color(0xFF201317))
    ThemeChoice.PURPLE -> HifiPalette(Color(0xFF15121C), Color(0xFF231E2E), Color(0xE5282333), Color(0xFFC1AEDB), Color(0xFF493A60), Color(0xFFF4EFFA), Color(0xFFC1B6CD), Color(0xFFADA0BE), Color(0xFF2C2539), Color(0xFF3B304C), Color(0xFF38294F), Color(0xFF29253D), Color(0xFF1B1428))
}

private val LocalPalette = staticCompositionLocalOf { paletteFor(ThemeChoice.SAGE) }
private val LocalGlass = staticCompositionLocalOf { false }

object HifiColors {
    val Base: Color @Composable get() = LocalPalette.current.base
    val Panel: Color @Composable get() = LocalPalette.current.panel
    val Tile: Color @Composable get() = LocalPalette.current.tile
    val Accent: Color @Composable get() = LocalPalette.current.accent
    val Selected: Color @Composable get() = LocalPalette.current.selected
    val Text: Color @Composable get() = LocalPalette.current.text
    val Secondary: Color @Composable get() = LocalPalette.current.secondary
    val Muted: Color @Composable get() = LocalPalette.current.muted
    val TabTrack: Color @Composable get() = LocalPalette.current.tabTrack
    val Artwork: Color @Composable get() = LocalPalette.current.artwork
}
val TileShape = RoundedCornerShape(18.dp)
val PlayerShape = RoundedCornerShape(24.dp)

@Composable
fun HifiTheme(theme: ThemeChoice, glass: Boolean, content: @Composable () -> Unit) {
    val p = remember(theme, glass) {
        val original = paletteFor(theme)
        if (!glass) original else original.copy(
            panel = original.panel.copy(alpha = if (original.light) .93f else .88f),
            tile = original.tile.copy(alpha = if (original.light) .79f else .70f),
            selected = original.selected.copy(alpha = .87f),
            artwork = original.artwork.copy(alpha = .78f),
            tabTrack = original.tabTrack.copy(alpha = .70f)
        )
    }
    val scheme = if (p.light) lightColorScheme(primary = p.accent, onPrimary = p.onAccent,
        primaryContainer = p.selected, onPrimaryContainer = p.text,
        background = p.base, onBackground = p.text, surface = p.panel, onSurface = p.text,
        surfaceVariant = p.tile, onSurfaceVariant = p.secondary, outline = p.muted,
        secondary = p.accent, onSecondary = p.onAccent, secondaryContainer = p.selected, onSecondaryContainer = p.text,
        surfaceContainer = p.panel, surfaceContainerHigh = p.panel, surfaceContainerHighest = p.artwork,
        surfaceContainerLow = p.tile, surfaceContainerLowest = p.base)
    else darkColorScheme(primary = p.accent, onPrimary = p.onAccent,
        primaryContainer = p.selected, onPrimaryContainer = p.text,
        background = p.base, onBackground = p.text, surface = p.panel, onSurface = p.text,
        surfaceVariant = p.tile, onSurfaceVariant = p.secondary, outline = p.muted,
        secondary = p.accent, onSecondary = p.onAccent, secondaryContainer = p.selected, onSecondaryContainer = p.text,
        surfaceContainer = p.panel, surfaceContainerHigh = p.panel, surfaceContainerHighest = p.artwork,
        surfaceContainerLow = p.tile, surfaceContainerLowest = p.base)
    CompositionLocalProvider(LocalPalette provides p, LocalGlass provides glass) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides p.text) { content() }
        }
    }
}

/** Lightweight frosted finish shared by cards, tabs and player. */
@Composable
fun glassBorder(): BorderStroke? {
    if (!LocalGlass.current) return null
    val p = LocalPalette.current
    val highlight = if (p.light) Color.White.copy(alpha = .95f) else Color.White.copy(alpha = .20f)
    val shadow = if (p.light) p.accent.copy(alpha = .22f) else p.accent.copy(alpha = .10f)
    return remember(highlight, shadow) {
        BorderStroke(1.dp, Brush.linearGradient(listOf(highlight, shadow, shadow, highlight.copy(alpha = .10f))))
    }
}

@Composable
fun LivingBackground(modifier: Modifier = Modifier, animated: Boolean) {
    val p = LocalPalette.current
    if (!animated) {
        Box(modifier.background(p.base))
        return
    }
    val phase = rememberInfiniteTransition(label = "ambient").animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "phase")
    // Cache the gradient brushes; only their positions change in the draw phase.
    Box(modifier.drawWithCache {
        val radius = size.maxDimension * .68f
        val glowA = lerp(p.glow1, p.accent, if (p.light) .15f else .25f)
        val glowB = lerp(p.glow2, p.accent, if (p.light) .08f else .16f)
        val a = Brush.radialGradient(listOf(glowA, glowA.copy(alpha = .52f), glowA.copy(alpha = 0f)),
            center = Offset.Zero, radius = radius)
        val b = Brush.radialGradient(listOf(glowB, glowB.copy(alpha = .46f), glowB.copy(alpha = 0f)),
            center = Offset.Zero, radius = radius * .85f)
        onDrawBehind {
            drawRect(p.base)
            val t = phase.value
            translate(size.width * (.5f + .43f * sin(t)), size.height * (.36f + .29f * cos(t))) {
                drawCircle(a, radius = radius, center = Offset.Zero)
            }
            translate(size.width * (.5f - .42f * sin(t)), size.height * (.65f - .28f * cos(t))) {
                drawCircle(b, radius = radius * .85f, center = Offset.Zero)
            }
        }
    })
}

/** A single indicator follows the pager's actual scroll position, including finger drags. */
@Composable
fun BubbleTabs(tabs: List<String>, pager: PagerState, onSelect: (Int) -> Unit) {
    if (tabs.size <= 1) return
    val border = glassBorder()
    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(CircleShape).background(HifiColors.TabTrack.copy(alpha = if (LocalGlass.current) .40f else .48f))
            .then(if (border != null) Modifier.border(border, CircleShape) else Modifier).padding(4.dp)
            .selectableGroup()
    ) {
        val tabWidth = maxOf(maxWidth / tabs.size, 88.dp)
        val scroll = rememberScrollState()
        val viewport = maxWidth
        val density = LocalDensity.current
        LaunchedEffect(pager.currentPage, tabWidth, viewport) {
            val center = with(density) { (tabWidth * (pager.currentPage + .5f) - viewport / 2).roundToPx() }
            scroll.animateScrollTo(center.coerceIn(0, scroll.maxValue))
        }
        Box(Modifier.horizontalScroll(scroll)) {
        Box(Modifier.width(tabWidth * tabs.size)) {
        Box(
            Modifier
                .offset {
                    val page = (pager.currentPage + pager.currentPageOffsetFraction)
                        .coerceIn(0f, tabs.lastIndex.toFloat())
                    IntOffset((tabWidth.toPx() * page).roundToInt(), 0)
                }
                .width(tabWidth).height(42.dp)
                .clip(CircleShape).background(HifiColors.Selected)
                .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, name ->
                val selected = pager.currentPage == index
                val color by animateColorAsState(
                    if (selected) HifiColors.Text else HifiColors.Secondary,
                    animationSpec = tween(130), label = "tab text"
                )
                Box(
                    Modifier.width(tabWidth).height(42.dp).clip(CircleShape)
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
    }
}

/** Mirrored translucent edge protection; scroll content remains visible behind it. */
@Composable
fun Modifier.edgeScrim(top: Boolean): Modifier {
    val dark = HifiColors.Base.copy(alpha = .92f)
    val mid = HifiColors.Base.copy(alpha = .65f)
    val clear = HifiColors.Base.copy(alpha = 0f)
    return background(if (top) Brush.verticalGradient(0f to dark, .70f to mid, 1f to clear)
        else Brush.verticalGradient(0f to clear, .30f to mid, 1f to dark))
}
