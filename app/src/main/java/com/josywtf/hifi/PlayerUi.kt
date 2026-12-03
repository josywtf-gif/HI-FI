package com.josywtf.hifi

import androidx.compose.foundation.background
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
    modifier: Modifier, animated: Boolean, artwork: ArtworkRef?, title: String, artist: String,
    mediaId: String, position: Long, duration: Long, playing: Boolean, hasError: Boolean,
    onClose: () -> Unit, onToggle: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSeek: (Long) -> Unit
) {
    Box(modifier.background(HifiColors.Base)) {
        LivingBackground(Modifier.matchParentSize(), animated)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 22.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Свернуть плеер")
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 38.dp, height = 4.dp)
                        .background(HifiColors.Muted.copy(alpha = .65f), CircleShape))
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
                        CoverArea(artwork, Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp))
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
    Surface(Modifier.fillMaxWidth(), shape = PlayerShape, color = HifiColors.Panel,
        contentColor = HifiColors.Text, border = glassBorder(), tonalElevation = 0.dp) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(artist, color = HifiColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            var scrubbing by remember(mediaId) { mutableStateOf<Float?>(null) }
            Slider(value = scrubbing ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                onValueChange = { scrubbing = it }, onValueChangeFinished = {
                    scrubbing?.let { onSeek((it * duration).toLong()) }; scrubbing = null
                }, enabled = duration > 0)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(timeLabel(scrubbing?.let { (it * duration).toLong() } ?: position), color = HifiColors.Secondary)
                Text(timeLabel(duration), color = HifiColors.Secondary)
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = onPrevious) { Text("‹‹", style = MaterialTheme.typography.headlineSmall) }
                Button(onClick = onToggle, modifier = Modifier.size(width = 84.dp, height = 56.dp),
                    shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                    Text(if (playing) "Ⅱ" else "▶", style = MaterialTheme.typography.headlineSmall)
                }
                TextButton(onClick = onNext) { Text("››", style = MaterialTheme.typography.headlineSmall) }
            }
            if (hasError) Text("Не удалось воспроизвести файл", color = HifiColors.Secondary)
        }
    }
}
