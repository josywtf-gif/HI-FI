package com.josywtf.hifi

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { HifiTheme { HifiApp() } }
    }
}

@Composable
private fun HifiApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var loading by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(granted, refresh) {
        if (!granted) return@LaunchedEffect
        loading = true
        scanError = false
        try { tracks = scanLibrary(context) }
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
    val tabs = listOf("Треки", "Альбомы", "Артисты", "Настройки")
    val pager = rememberPagerState(pageCount = { tabs.size })
    var fullPlayer by remember { mutableStateOf(false) }
    var group by remember { mutableStateOf<Pair<Int, String>?>(null) }
    BackHandler(group != null && group?.first == pager.currentPage) { group = null }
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
    val bottomSpace = if (current != null) 118.dp else 24.dp
    Box(Modifier.fillMaxSize().background(HifiColors.Base)) {
        LivingBackground(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(HifiColors.Base, HifiColors.Base.copy(alpha = .35f), Color.Transparent))).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                    .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("HI-FI", color = HifiColors.Text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    if (pager.currentPage != 3) IconButton(onClick = { refresh++ }, enabled = granted,
                        modifier = Modifier.background(HifiColors.TabTrack, CircleShape)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить медиатеку",
                            tint = if (granted) HifiColors.Accent else HifiColors.Muted)
                    }
                }
                BubbleTabs(tabs, pager) { index -> scope.launch { pager.animateScrollToPage(index) } }
                Spacer(Modifier.height(6.dp))
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).navigationBarsPadding(), verticalAlignment = Alignment.Top) { page ->
                if (page == 3) SettingsPage(bottomSpace)
                else if (!granted) MessagePage("Медиатека", "Разрешите доступ к аудиофайлам на устройстве.", "Разрешить") { launcher.launch(permission) }
                else if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else if (scanError) MessagePage("Не удалось прочитать медиатеку", "Проверьте доступ к файлам.", "Повторить") { refresh++ }
                else if (tracks.isEmpty()) MessagePage("Пока нет музыки", "Добавьте аудиофайлы на устройство и обновите медиатеку.", "Обновить") { refresh++ }
                else {
                    val groups = remember(tracks, page) {
                        when (page) { 1 -> tracks.groupBy { it.album + " • " + it.artist }; 2 -> tracks.groupBy { it.artist }; else -> emptyMap() }
                    }
                    val selected = group?.takeIf { it.first == page }?.second
                    val visible = if (page == 0) tracks else groups[selected].orEmpty()
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, bottomSpace),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (controllerFailed) item { Text("Не удалось подключиться к аудиодвижку", color = HifiColors.Secondary) }
                        if (page != 0 && selected == null) {
                            items(groups.keys.sorted(), key = { it }) { name ->
                                LibraryTile(name, groups[name].orEmpty().size.toString() + " треков", null, true) { group = page to name }
                            }
                        } else {
                            if (selected != null) item { TextButton(onClick = { group = null }) { Text("‹  " + selected) } }
                            items(visible, key = { it.uri.toString() }) { track ->
                                LibraryTile(track.title, track.artist, timeLabel(track.duration), controller != null,
                                    selected = current?.mediaId == track.uri.toString()) { play(visible, visible.indexOf(track)) }
                            }
                        }
                    }
                }
            }
        }
        if (current != null) {
            Surface(modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).fillMaxWidth(),
                color = HifiColors.Panel, contentColor = HifiColors.Text, shape = PlayerShape, tonalElevation = 0.dp,
                border = BorderStroke(1.dp, HifiColors.Muted.copy(alpha = .22f)), shadowElevation = 6.dp) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(onClick = { fullPlayer = true }, color = Color.Transparent, contentColor = HifiColors.Text, shape = TileShape,
                        modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(current.mediaMetadata.title?.toString() ?: "Трек", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(if (playbackError != null) "Ошибка воспроизведения" else current.mediaMetadata.artist?.toString().orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis, color = HifiColors.Secondary, style = MaterialTheme.typography.bodySmall)
                            if (duration > 0) LinearProgressIndicator(progress = { (position.toFloat() / duration).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                        }
                    }
                    Button(onClick = { toggle() }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(if (playing) "Ⅱ" else "▶", style = MaterialTheme.typography.titleLarge) }
                    TextButton(onClick = { player?.seekToNextMediaItem() }, enabled = remember(revision, player) { player?.hasNextMediaItem() == true }) { Text("»", style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
    }
    if (fullPlayer && current != null) Dialog(onDismissRequest = { fullPlayer = false }) {
        Surface(color = HifiColors.Panel, contentColor = HifiColors.Text, shape = PlayerShape) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("♫", color = HifiColors.Accent, style = MaterialTheme.typography.displayLarge)
                Spacer(Modifier.height(20.dp))
                Text(current.mediaMetadata.title?.toString().orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(current.mediaMetadata.artist?.toString().orEmpty(), color = HifiColors.Secondary)
                var scrubbing by remember(current.mediaId) { mutableStateOf<Float?>(null) }
                Slider(value = scrubbing ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                    onValueChange = { scrubbing = it }, onValueChangeFinished = {
                        scrubbing?.let { player?.seekTo((it * duration).toLong()) }; scrubbing = null
                    }, enabled = duration > 0)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(timeLabel(position)); Text(timeLabel(duration))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { player?.seekToPrevious() }) { Text("‹‹") }
                    Button(onClick = { toggle() }) { Text(if (playing) "Пауза" else "Играть") }
                    TextButton(onClick = { player?.seekToNextMediaItem() }) { Text("››") }
                }
                if (playbackError != null) Text("Не удалось воспроизвести файл", color = HifiColors.Secondary)
                TextButton(onClick = { fullPlayer = false }) { Text("Закрыть") }
            }
        }
    }
}

@Composable
private fun LibraryTile(title: String, subtitle: String, trailing: String?, enabled: Boolean, selected: Boolean = false, onClick: () -> Unit) {
    val tileColor by animateColorAsState(if (selected) HifiColors.Selected else HifiColors.Tile,
        animationSpec = tween(180), label = "track selection")
    Surface(onClick = onClick, enabled = enabled, shape = TileShape,
        color = tileColor, contentColor = HifiColors.Text, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(HifiColors.Artwork, TileShape),
                contentAlignment = Alignment.Center) {
                Text("♫", color = HifiColors.Accent, style = MaterialTheme.typography.titleLarge)
            }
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
private fun MessagePage(title: String, description: String, action: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(description, color = HifiColors.Secondary, modifier = Modifier.padding(vertical = 12.dp))
        Button(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun SettingsPage(bottomSpace: androidx.compose.ui.unit.Dp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, bottomSpace), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SettingsTile("Обновления", expanded == "updates", { expanded = if (expanded == "updates") null else "updates" }) {
                Text("Установлена версия " + BuildConfig.VERSION_NAME, color = HifiColors.Secondary)
                Button(enabled = !checking, onClick = {
                    checking = true; status = ""; release = null
                    scope.launch {
                        try {
                            val latest = latestRelease()
                            if (latest == null) status = "Релизы пока не опубликованы"
                            else if (isNewerVersion(latest.version, BuildConfig.VERSION_NAME)) {
                                release = latest; status = "Доступна версия " + latest.version
                            } else status = "Установлена актуальная версия"
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { status = "Не удалось проверить обновления" }
                        finally { checking = false }
                    }
                }) { Text(if (checking) "Проверка…" else "Проверить обновления") }
                if (status.isNotEmpty()) Text(status)
                release?.let { item ->
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.page))) }.onFailure { status = "Не удалось открыть браузер" } }) { Text("Открыть релиз") }
                }
            }
        }
        item {
            SettingsTile("О программе", expanded == "about", { expanded = if (expanded == "about") null else "about" }) {
                Text("HI-FI · " + BuildConfig.VERSION_NAME)
                Text("Разработчик: josywtf", color = HifiColors.Secondary)
                Text("Локальная музыка · Android Media3", color = HifiColors.Secondary)
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/josywtf-gif/HI-FI"))) } }) { Text("GitHub") }
            }
        }
    }
}

@Composable
private fun SettingsTile(title: String, expanded: Boolean, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = TileShape, color = HifiColors.Tile, contentColor = HifiColors.Text, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.animateContentSize()) {
            Surface(onClick = onClick, color = Color.Transparent, contentColor = HifiColors.Text, shape = TileShape) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    val rotation by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = if (expanded) "Свернуть" else "Раскрыть",
                        modifier = Modifier.rotate(rotation))
                }
            }
            AnimatedVisibility(expanded) { Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
        }
    }
}
