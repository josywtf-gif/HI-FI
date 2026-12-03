package com.josywtf.hifi

import android.content.ComponentName
import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        cleanupInstalledUpdates(this)
        val store = PreferenceStore(this)
        setContent {
            var preferences by remember { mutableStateOf(store.read()) }
            val light = preferences.theme == ThemeChoice.LIGHT
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = light
                bars.isAppearanceLightNavigationBars = light
            }
            HifiTheme(preferences.theme, preferences.glass) {
                HifiApp(preferences, store) { updated ->
                    store.write(updated)
                    preferences = updated
                }
            }
        }
    }
}

@Composable
private fun HifiApp(preferences: LibraryPreferences, store: PreferenceStore, onPreferences: (LibraryPreferences) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var loading by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var settings by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(preferences.folders, refresh) {
        tracks = emptyList()
        scanError = false
        if (preferences.folders.isEmpty()) { loading = false; return@LaunchedEffect }
        loading = true
        try { tracks = scanLibrary(context, preferences.folders) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { scanError = true }
        finally { loading = false }
    }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    var controllerFailed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) { revision++ }
        }
        var active = true
        future.addListener({
            if (active) {
                try { controller = future.get().also { it.addListener(listener) }; revision++ }
                catch (_: Exception) { controllerFailed = true }
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            active = false
            controller?.removeListener(listener)
            MediaController.releaseFuture(future)
        }
    }
    val player = controller
    val playing = remember(revision, player) { player?.isPlaying == true }
    val current = remember(revision, player) { player?.currentMediaItem }
    val playbackError = remember(revision, player) { player?.playerError }
    var position by remember { mutableLongStateOf(0) }
    var duration by remember { mutableLongStateOf(0) }
    LaunchedEffect(player, revision) {
        while (true) {
            position = player?.currentPosition?.coerceAtLeast(0) ?: 0
            duration = player?.duration?.coerceAtLeast(0) ?: 0
            if (!playing) break
            delay(350)
        }
    }
    val tabs = MusicTab.entries.filter { it in preferences.tabs }
    val pager = rememberPagerState(pageCount = { tabs.size })
    var expansion by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var dragStart by remember { mutableFloatStateOf(0f) }
    fun settlePlayer(open: Boolean) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(expansion, if (open) 1f else 0f, animationSpec = tween(280, easing = FastOutSlowInEasing)) { value, _ ->
                expansion = value.coerceIn(0f, 1f)
            }
        }
    }
    val artworkById = remember(tracks) { tracks.associateBy { it.uri.toString() } }
    val currentArtwork = remember(current?.mediaId, artworkById) {
        current?.mediaId?.takeIf { it.isNotBlank() }?.let { id ->
            artworkById[id]?.artwork ?: ArtworkRef(Uri.parse(id))
        }
    }
    LaunchedEffect(current == null) {
        if (current == null && expansion > 0f) settlePlayer(false)
    }
    var group by remember { mutableStateOf<Pair<MusicTab, String>?>(null) }
    LaunchedEffect(tabs) {
        if (pager.currentPage >= tabs.size) pager.scrollToPage(tabs.lastIndex)
        if (group?.first?.let { it !in tabs } == true) group = null
    }
    BackHandler(expansion > 0f || settings || (group != null && group?.first == tabs.getOrNull(pager.currentPage))) {
        if (expansion > 0f) settlePlayer(false) else if (settings) settings = false else group = null
    }
    fun play(queue: List<Track>, index: Int) {
        val c = controller ?: return
        c.setMediaItems(queue.map { it.mediaItem() }, index, 0)
        c.prepare()
        c.play()
    }
    fun toggle() {
        player?.let {
            if (it.playWhenReady) it.pause()
            else { if (it.playbackState == Player.STATE_IDLE) it.prepare()
                if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition()
                it.play() }
        }
    }
    // Observe real scroll consumption without intercepting gestures or changing list state.
    val scrollPulse = remember { mutableLongStateOf(0L) }
    val scrollTravel = remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val pixelsPerDp = density.density
    val scrollObserver = remember(pixelsPerDp) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed != Offset.Zero) {
                    val delta = if (consumed.y != 0f) consumed.y else consumed.x
                    scrollTravel.floatValue = (scrollTravel.floatValue + delta / pixelsPerDp) % 360f
                    scrollPulse.longValue++
                }
                return Offset.Zero
            }
        }
    }
    var scrolling by remember { mutableStateOf(false) }
    LaunchedEffect(scrollPulse) {
        snapshotFlow { scrollPulse.longValue }.collectLatest { pulse ->
            if (pulse == 0L) return@collectLatest
            scrolling = true
            delay(65)
            scrolling = false
        }
    }
    val reflectionActive = preferences.glass && (scrolling || (!settings && pager.isScrollInProgress))
    val sheen = animateFloatAsState(
        targetValue = if (reflectionActive) 1f else 0f,
        animationSpec = tween(if (reflectionActive) 85 else 260, easing = FastOutSlowInEasing),
        label = "scroll reflection"
    )
    val glassMotion = remember(sheen, scrollTravel) { GlassMotion(sheen, scrollTravel) }
    var topHeight by remember { mutableIntStateOf(0) }
    var bottomHeight by remember { mutableIntStateOf(0) }
    val topSpace = with(density) { topHeight.toDp() }
    val bottomSpace = with(density) { bottomHeight.toDp() }
    CompositionLocalProvider(LocalGlassSheen provides glassMotion) {
    BoxWithConstraints(Modifier.fillMaxSize().background(HifiColors.Base)
        .then(if (preferences.glass) Modifier.nestedScroll(scrollObserver) else Modifier)) {
        val travel = constraints.maxHeight.coerceAtLeast(1).toFloat()
        val flingThreshold = with(LocalDensity.current) { 600.dp.toPx() }
        val dragState = rememberDraggableState { delta ->
            expansion = (expansion - delta / travel).coerceIn(0f, 1f)
        }
        val playerDrag = Modifier.draggable(
            state = dragState, orientation = Orientation.Vertical, enabled = current != null,
            onDragStarted = { settleJob?.cancel(); dragStart = expansion },
            onDragStopped = { velocity ->
                val open = when {
                    velocity < -flingThreshold -> true
                    velocity > flingThreshold -> false
                    dragStart < .5f -> expansion > .16f
                    else -> expansion > .84f
                }
                settlePlayer(open)
            }
        )
        LivingBackground(Modifier.matchParentSize(), animated = preferences.animated)
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            if (settings) PreferencesPage(preferences, store, onPreferences, topSpace, bottomSpace) { refresh++ }
            else HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.Top) { page ->
                val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                if (preferences.folders.isEmpty()) MessagePage("Медиатека", "Выберите папки с музыкой в настройках.", "Выбрать папки", Modifier.padding(top = topSpace, bottom = bottomSpace)) { settings = true }
                else if (loading) Box(Modifier.fillMaxSize().padding(top = topSpace, bottom = bottomSpace), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else if (scanError) MessagePage("Не удалось прочитать медиатеку", "Проверьте выбранные папки и разрешения.", "Настройки", Modifier.padding(top = topSpace, bottom = bottomSpace)) { settings = true }
                else if (tracks.isEmpty()) MessagePage("Пока нет музыки", "Добавьте аудиофайлы на устройство и обновите медиатеку.", "Обновить", Modifier.padding(top = topSpace, bottom = bottomSpace)) { refresh++ }
                else {
                    val groups = remember(tracks, tab) {
                        when (tab) {
                            MusicTab.ALBUMS -> tracks.groupBy { it.album + " • " + it.artist }
                            MusicTab.ARTISTS -> tracks.groupBy { it.artist }
                            MusicTab.FOLDERS -> tracks.groupBy { it.folder }
                            MusicTab.GENRES -> tracks.groupBy { it.genre }
                            MusicTab.TRACKS -> emptyMap()
                        }
                    }
                    val selected = group?.takeIf { it.first == tab && it.second in groups }?.second
                    val visible = if (tab == MusicTab.TRACKS) tracks else groups[selected].orEmpty()
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, topSpace, 16.dp, bottomSpace),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (controllerFailed) item { Text("Не удалось подключиться к аудиодвижку", color = HifiColors.Secondary) }
                        if (tab != MusicTab.TRACKS && selected == null) {
                            items(groups.keys.sorted(), key = { it }) { name ->
                                LibraryTile(name, groups[name].orEmpty().size.toString() + " треков", null, true,
                                    artwork = groups[name]?.firstOrNull()?.artwork) { group = tab to name }
                            }
                        } else {
                            if (selected != null) item { TextButton(onClick = { group = null }) { Text("‹  " + selected) } }
                            items(visible, key = { it.uri.toString() }) { track ->
                                LibraryTile(track.title, track.artist, timeLabel(track.duration), controller != null,
                                    selected = current?.mediaId == track.uri.toString(), artwork = track.artwork) { play(visible, visible.indexOf(track)) }
                            }
                        }
                    }
                }
            }
            Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .onSizeChanged { topHeight = it.height }.edgeScrim(top = true).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                    .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (settings) IconButton(onClick = { settings = false }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
                    }
                    Text(if (settings) "Настройки" else "HI-FI", color = HifiColors.Text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    if (!settings) IconButton(onClick = { settings = true },
                        modifier = Modifier.clip(CircleShape).background(HifiColors.TabTrack.copy(alpha = .50f), CircleShape).glassSheen()) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = HifiColors.Accent)
                    }
                }
                if (!settings && tabs.size > 1) BubbleTabs(tabs.map { it.label }, pager) { index -> scope.launch { pager.animateScrollToPage(index) } }
                Spacer(Modifier.height(18.dp))
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { bottomHeight = it.height }.edgeScrim(top = false)
                .navigationBarsPadding().padding(top = 24.dp, bottom = 8.dp)) {
                UpdateControl(visible = settings)
                Surface(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth().then(playerDrag),
                        color = HifiColors.Panel, contentColor = HifiColors.Text, shape = PlayerShape, tonalElevation = 0.dp,
                        border = glassBorder() ?: BorderStroke(1.dp, HifiColors.Muted.copy(alpha = .22f)), shadowElevation = 6.dp) {
                        Row(Modifier.glassSheen().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(onClick = { settlePlayer(true) }, enabled = current != null, color = Color.Transparent, contentColor = HifiColors.Text, shape = TileShape,
                                modifier = Modifier.weight(1f)) {
                                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TrackArtwork(currentArtwork, Modifier.size(46.dp))
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(current?.mediaMetadata?.title?.toString() ?: "Ничего не играет", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                    Text(if (playbackError != null) "Ошибка воспроизведения" else current?.mediaMetadata?.artist?.toString() ?: "Выберите трек", maxLines = 1, overflow = TextOverflow.Ellipsis, color = HifiColors.Secondary, style = MaterialTheme.typography.bodySmall)
                                    LinearProgressIndicator(progress = { if (duration > 0 && current != null) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                                }
                                }
                            }
                            Button(onClick = { toggle() }, enabled = current != null, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(if (playing) "Ⅱ" else "▶", style = MaterialTheme.typography.titleLarge) }
                            TextButton(onClick = { player?.seekToNextMediaItem() }, enabled = remember(revision, player) { player?.hasNextMediaItem() == true }) { Text("»", style = MaterialTheme.typography.titleLarge) }
                        }
                    }
            }
        }
        if (expansion > 0f && current != null) {
            FullPlayerScreen(
                modifier = Modifier.fillMaxSize()
                    .offset { IntOffset(0, ((1f - expansion) * travel).roundToInt()) }
                    .then(playerDrag),
                animated = preferences.animated,
                artwork = currentArtwork, title = current.mediaMetadata.title?.toString().orEmpty(),
                artist = current.mediaMetadata.artist?.toString().orEmpty(), mediaId = current.mediaId,
                position = position, duration = duration, playing = playing, hasError = playbackError != null,
                onClose = { settlePlayer(false) }, onToggle = { toggle() },
                onPrevious = { player?.seekToPrevious() }, onNext = { player?.seekToNextMediaItem() },
                onSeek = { player?.seekTo(it) }
            )
        }
    }
    }
}

@Composable
private fun LibraryTile(title: String, subtitle: String, trailing: String?, enabled: Boolean, selected: Boolean = false, artwork: ArtworkRef? = null, onClick: () -> Unit) {
    val tileColor by animateColorAsState(if (selected) HifiColors.Selected else HifiColors.Tile,
        animationSpec = tween(180), label = "track selection")
    Surface(onClick = onClick, enabled = enabled, shape = TileShape,
        color = tileColor, contentColor = HifiColors.Text, border = glassBorder(), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.glassSheen().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(artwork, Modifier.size(42.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, color = HifiColors.Secondary,
                    style = MaterialTheme.typography.bodySmall)
            }
            trailing?.let { Text(it, color = HifiColors.Muted, style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable
private fun MessagePage(title: String, description: String, action: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(description, color = HifiColors.Secondary, modifier = Modifier.padding(vertical = 12.dp))
        Button(onClick = onClick) { Text(action) }
    }
}

@Composable
fun SettingsTile(title: String, expanded: Boolean, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = PlayerShape, color = HifiColors.Panel, contentColor = HifiColors.Text, border = glassBorder(), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.glassSheen()) {
            Surface(onClick = onClick, color = Color.Transparent, contentColor = HifiColors.Text, shape = PlayerShape) {
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    val rotation by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, animationSpec = tween(160, easing = FastOutSlowInEasing), label = "arrow")
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = if (expanded) "Свернуть" else "Раскрыть",
                        modifier = Modifier.rotate(rotation))
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(190, easing = FastOutSlowInEasing)) +
                    fadeIn(animationSpec = tween(130)),
                exit = shrinkVertically(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                    fadeOut(animationSpec = tween(100))
            ) {
                Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}
