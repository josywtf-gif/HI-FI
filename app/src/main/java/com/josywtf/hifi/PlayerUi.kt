package com.josywtf.hifi

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Full-screen layer in the same activity, driven by the mini player's shared drag state. */
@Composable
fun FullPlayerScreen(
    modifier: Modifier, animated: Boolean, glass: Boolean, artwork: ArtworkRef?, title: String, artist: String,
    mediaId: String, position: Long, duration: Long, playing: Boolean, hasError: Boolean,
    onClose: () -> Unit, onToggle: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSeek: (Long) -> Unit
) {
    val backdrop = HifiColors.Base.copy(alpha = if (!glass) 1f else if (Build.VERSION.SDK_INT >= 31) .68f else .90f)
    Box(modifier.background(backdrop)) {
        if (!glass) LivingBackground(Modifier.matchParentSize(), animated)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Свернуть плеер")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(width = 34.dp, height = 4.dp)
                        .background(HifiColors.Muted.copy(alpha = .50f), CircleShape))
                    Text("Сейчас играет", style = MaterialTheme.typography.labelMedium, color = HifiColors.Secondary)
                }
                Spacer(Modifier.size(48.dp))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val landscape = maxWidth > maxHeight * 1.25f
                if (landscape) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        CoverArea(artwork, Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            PlayerControls(title, artist, mediaId, position, duration, playing, hasError,
                                onToggle, onPrevious, onNext, onSeek)
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        CoverArea(artwork, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp))
                        PlayerControls(title, artist, mediaId, position, duration, playing, hasError,
                            onToggle, onPrevious, onNext, onSeek)
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverArea(artwork: ArtworkRef?, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        TrackArtwork(artwork, Modifier.size(minOf(maxWidth, maxHeight)), large = true)
    }
}

@Composable
private fun PlayerControls(
    title: String, artist: String, mediaId: String, position: Long, duration: Long,
    playing: Boolean, hasError: Boolean, onToggle: () -> Unit, onPrevious: () -> Unit,
    onNext: () -> Unit, onSeek: (Long) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis, color = HifiColors.Text)
            Spacer(Modifier.height(4.dp))
            Text(artist, color = HifiColors.Secondary, style = MaterialTheme.typography.bodyLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            var scrubbing by remember(mediaId) { mutableStateOf<Float?>(null) }
            Slider(value = scrubbing ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                onValueChange = { scrubbing = it }, onValueChangeFinished = {
                    scrubbing?.let { onSeek((it * duration).toLong()) }; scrubbing = null
                }, enabled = duration > 0)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(timeLabel(scrubbing?.let { (it * duration).toLong() } ?: position), color = HifiColors.Secondary)
                Text(timeLabel(duration), color = HifiColors.Secondary)
            }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(56.dp)) {
                    TransportGlyph("Предыдущий трек", HifiColors.Text, Modifier.size(28.dp), -1)
                }
                Spacer(Modifier.width(20.dp))
                Button(onClick = onToggle, modifier = Modifier.size(72.dp),
                    shape = RoundedCornerShape(26.dp), contentPadding = PaddingValues(0.dp)) {
                    TransportGlyph(if (playing) "Пауза" else "Воспроизвести", LocalContentColor.current,
                        Modifier.size(32.dp), if (playing) 2 else 0)
                }
                Spacer(Modifier.width(20.dp))
                IconButton(onClick = onNext, modifier = Modifier.size(56.dp)) {
                    TransportGlyph("Следующий трек", HifiColors.Text, Modifier.size(28.dp), 1)
                }
            }
            if (hasError) Text("Не удалось воспроизвести файл", color = HifiColors.Secondary)
    }
}

/** Compact vector playback symbols without adding an icon library. */
@Composable
private fun TransportGlyph(label: String, color: Color, modifier: Modifier, kind: Int) {
    Canvas(modifier.semantics { contentDescription = label }) {
        val w = size.width
        val h = size.height
        if (kind == 2) {
            for (x in listOf(.27f, .58f)) {
                drawRoundRect(color, Offset(w * x, h * .18f), Size(w * .15f, h * .64f),
                    CornerRadius(w * .035f))
            }
        } else {
            val left = kind == -1
            val start = if (left) .70f else .25f
            val end = if (left) .28f else .78f
            val triangle = Path().apply {
                moveTo(w * start, h * .17f)
                lineTo(w * end, h * .50f)
                lineTo(w * start, h * .83f)
                close()
            }
            drawPath(triangle, color)
            if (kind != 0) {
                drawRoundRect(color, Offset(w * if (left) .17f else .78f, h * .17f),
                    Size(w * .09f, h * .66f), CornerRadius(w * .025f))
            }
        }
    }
}
