package com.overplayer.app

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.google.common.util.concurrent.ListenableFuture
import coil.compose.AsyncImage

private data class ThemePack(
    val name: String, val bg: Color, val surface: Color, val card: Color,
    val accent: Color, val second: Color, val text: Color = Color(0xFFF4F5FC),
    val muted: Color = Color(0xFFA6ADC2)
)
private val themes = listOf(
    ThemePack("Aurora", Color(0xFF090B18), Color(0xFF11172A), Color(0xFF19243A), Color(0xFF9B6BFF), Color(0xFF22D3EE)),
    ThemePack("Ocean", Color(0xFF07131B), Color(0xFF102630), Color(0xFF183744), Color(0xFF21C7C9), Color(0xFF3287D8)),
    ThemePack("Sunset", Color(0xFF190D12), Color(0xFF2A171D), Color(0xFF39202A), Color(0xFFFF8066), Color(0xFFFFB45F)),
    ThemePack("Rose", Color(0xFF180D19), Color(0xFF29172B), Color(0xFF3A2140), Color(0xFFEC69B7), Color(0xFF9C69E8)),
    ThemePack("Emerald", Color(0xFF091710), Color(0xFF14271D), Color(0xFF1D3829), Color(0xFF36C98B), Color(0xFFA5D65A)),
    ThemePack("Midnight", Color(0xFF090D1C), Color(0xFF151C32), Color(0xFF202B48), Color(0xFF718BFF), Color(0xFF9C7BFF)),
    ThemePack("Amber", Color(0xFF191208), Color(0xFF2B2112), Color(0xFF3A2D19), Color(0xFFE5A33D), Color(0xFFF0CF68)),
    ThemePack("Arctic", Color(0xFF09151D), Color(0xFF142630), Color(0xFF1E3542), Color(0xFF62B8F4), Color(0xFF9CE6F2)),
    ThemePack("Cyberpunk", Color(0xFF100918), Color(0xFF21142B), Color(0xFF321D40), Color(0xFFFF4FD8), Color(0xFF39E7FF)),
    ThemePack("Crimson", Color(0xFF180B11), Color(0xFF2A141D), Color(0xFF3A1B28), Color(0xFFFF657A), Color(0xFFFFAD75)),
    ThemePack("Ultraviolet", Color(0xFF100B1D), Color(0xFF201632), Color(0xFF30214A), Color(0xFFBD8CFF), Color(0xFF6E7BFF)),
    ThemePack("Graphite", Color(0xFF10151C), Color(0xFF1D2631), Color(0xFF2A3644), Color(0xFFB9C7D8), Color(0xFF718BA5)),
    ThemePack("Sapphire", Color(0xFF081326), Color(0xFF12233D), Color(0xFF1B3151), Color(0xFF5DA9FF), Color(0xFF45E0E8)),
    ThemePack("Toxic", Color(0xFF0D170D), Color(0xFF1B2918), Color(0xFF293B22), Color(0xFFB7F34A), Color(0xFF28D6A0)),
    ThemePack("Plasma", Color(0xFF170D20), Color(0xFF291633), Color(0xFF3A2148), Color(0xFFFF75A8), Color(0xFFA77BFF)),
    ThemePack("Copper", Color(0xFF21150F), Color(0xFF302017), Color(0xFF432C20), Color(0xFFF0A36B), Color(0xFFD76D54))
)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController by mutableStateOf<MediaController?>(null)
    private var tracks by mutableStateOf<List<AudioTrack>>(emptyList())
    private var audioPermission by mutableStateOf(false)
    private var micPermission by mutableStateOf(false)
    private var outputName by mutableStateOf("Phone speaker")
    private var bluetoothOutput by mutableStateOf(false)
    private var recognitionHistory by mutableStateOf<List<RecognitionRecord>>(emptyList())
    private var recognitionStatus by mutableStateOf("Tap the microphone to identify music playing nearby")
    private var recognitionShareVersion by mutableIntStateOf(0)
    private var externalRecognitionPending = false
    private lateinit var audioManager: AudioManager

    private val audioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        audioPermission = granted
        if (granted) loadTracks()
    }
    private val micPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micPermission = granted
        if (granted) launchRecognitionProvider()
        else recognitionStatus = "Microphone permission was denied. Allow it in Android Settings to identify nearby music."
    }
    private val routeCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshOutput()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshOutput()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        audioPermission = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        if (audioPermission) loadTracks() else audioPermissionLauncher.launch(permission)
        micPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        recognitionHistory = PlayerDataStore(this).recognitionHistory()
        consumeRecognitionShare(intent)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        refreshOutput()
        audioManager.registerAudioDeviceCallback(routeCallback, null)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({ runCatching { mediaController = controllerFuture?.get() } }, ContextCompat.getMainExecutor(this))
        setContent {
            OverPlayerRoot(
                tracks = tracks, controller = mediaController, audioPermission = audioPermission,
                requestAudio = { audioPermissionLauncher.launch(permission) },
                micPermission = micPermission,
                requestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                launchRecognition = { launchRecognitionProvider() },
                recognitionStatus = recognitionStatus, recognitionHistory = recognitionHistory,
                recognitionShareVersion = recognitionShareVersion,
                clearRecognitionHistory = { PlayerDataStore(this).clearRecognitionHistory(); recognitionHistory = emptyList() },
                outputName = outputName, bluetoothOutput = bluetoothOutput,
                refreshTracks = { loadTracks() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeRecognitionShare(intent)
    }

    private fun consumeRecognitionShare(source: Intent?) {
        if (source?.action != Intent.ACTION_SEND || source.type != "text/plain") return
        val shared = source.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subject = source.getStringExtra(Intent.EXTRA_SUBJECT)
        if (shared.isNotBlank()) {
            externalRecognitionPending = false
            PlayerDataStore(this).addRecognition(shared, subject)
            recognitionHistory = PlayerDataStore(this).recognitionHistory()
            recognitionShareVersion += 1
            recognitionStatus = "Recognition result saved to OverPlayer history."
            source.action = null
        }
    }

    private fun launchRecognitionProvider() {
        val pm = packageManager
        val candidates = listOf(
            "com.shazam.android" to "Shazam",
            "com.google.android.googlequicksearchbox" to "Google"
        )
        var lastError: Exception? = null
        for ((packageName, label) in candidates) {
            val target = pm.getLaunchIntentForPackage(packageName) ?: continue
            try {
                externalRecognitionPending = true
                recognitionStatus = if (label == "Shazam") "Shazam opened. Let it identify the nearby song, then Share the result to OverPlayer." else "Google opened. Tap its microphone, choose Search a song, then Share the result to OverPlayer if available."
                startActivity(target)
                return
            } catch (e: Exception) {
                lastError = e
                externalRecognitionPending = false
            }
        }
        recognitionStatus = if (lastError != null) "Could not launch the installed recognition app. Try opening it manually." else
            "No supported recognition app found. Install Shazam or Google to identify nearby music."
    }

    private fun loadTracks() {
        if (!audioPermission) return
        tracks = runCatching { AudioLibrary.load(this) }.getOrDefault(emptyList())
    }
    private fun refreshOutput() {
        val devices = runCatching { audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrDefault(emptyArray())
        val bt = devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
        bluetoothOutput = bt != null
        outputName = if (bt == null) "Phone speaker" else runCatching { bt.productName.toString().takeIf { it.isNotBlank() } }.getOrNull() ?: "Bluetooth audio"
    }
    override fun onResume() {
        super.onResume()
        val audioPermissionName = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        audioPermission = ContextCompat.checkSelfPermission(this, audioPermissionName) == PackageManager.PERMISSION_GRANTED
        micPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (::audioManager.isInitialized) refreshOutput()
        if (audioPermission) loadTracks()
        if (externalRecognitionPending) {
            externalRecognitionPending = false
            recognitionStatus = "Back in OverPlayer. If the song was identified, share its result to OverPlayer to add it to Recognition History."
        }
    }
    override fun onDestroy() {
        if (::audioManager.isInitialized) audioManager.unregisterAudioDeviceCallback(routeCallback)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}

private enum class Screen { LIBRARY, NOW_PLAYING, LYRICS, QUEUE, EQUALIZER, RECOGNITION, HISTORY, SEARCH, THEMES, FOLDERS, PLAYLISTS }

@Composable
private fun OverPlayerRoot(
    tracks: List<AudioTrack>, controller: MediaController?, audioPermission: Boolean,
    requestAudio: () -> Unit, micPermission: Boolean, requestMic: () -> Unit,
    launchRecognition: () -> Unit, recognitionStatus: String, recognitionHistory: List<RecognitionRecord>,
    recognitionShareVersion: Int, clearRecognitionHistory: () -> Unit,
    outputName: String, bluetoothOutput: Boolean, refreshTracks: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("overplayer_preferences", Context.MODE_PRIVATE) }
    var paletteName by remember { mutableStateOf(prefs.getString("theme", "Aurora") ?: "Aurora") }
    val palette = themes.firstOrNull { it.name == paletteName } ?: themes.first()
    var screen by remember { mutableStateOf(Screen.LIBRARY) }
    var drawer by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var libraryTab by remember { mutableStateOf("Songs") }
    var currentIndex by remember { mutableIntStateOf(0) }
    var hasSelectedTrack by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var favorites by remember { mutableStateOf(PlayerDataStore(context).favorites()) }
    var playCounts by remember { mutableStateOf(prefs.getString("play_counts", "")!!.split(",").mapNotNull {
        val bits = it.split(":"); if (bits.size == 2) bits[0].toLongOrNull()?.let { id -> id to (bits[1].toIntOrNull() ?: 0) } else null
    }.toMap()) }
    var recentIds by remember { mutableStateOf(prefs.getString("recent_ids", "")!!.split(",").mapNotNull { it.toLongOrNull() }) }
    var queue by remember { mutableStateOf(tracks) }
    var recognitionStarted by remember { mutableStateOf(false) }
    var recognitionMessage by remember { mutableStateOf("Tap the microphone to identify music playing nearby") }
    var eqOn by remember { mutableStateOf(false) }
    var advancedEq by remember { mutableStateOf(false) }
    var bass by remember { mutableFloatStateOf(50f) }
    var volume by remember { mutableFloatStateOf(100f) }
    var eqValues by remember { mutableStateOf(List(31) { 0f }) }
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(recognitionShareVersion) {
        if (recognitionShareVersion > 0) screen = Screen.HISTORY
    }

    val activeTrack = controller?.currentMediaItem?.let { item ->
        tracks.firstOrNull { it.id.toString() == item.mediaId }
    } ?: if (hasSelectedTrack) tracks.getOrNull(currentIndex) else null
    val trackTitle = controller?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() } ?: activeTrack?.title ?: "Nothing playing"
    val trackArtist = controller?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() } ?: activeTrack?.artist ?: "Choose a song from Library"
    val playingNow = controller?.isPlaying ?: isPlaying
    LaunchedEffect(controller) {
        while (true) {
            controller?.let {
                position = it.currentPosition.coerceAtLeast(0L)
                duration = it.duration.takeIf { d -> d > 0 } ?: activeTrack?.duration ?: 0L
                isPlaying = it.isPlaying
            }
            delay(500)
        }
    }
    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val id = mediaItem?.mediaId?.toLongOrNull() ?: return
                playCounts = playCounts + (id to ((playCounts[id] ?: 0) + 1))
                recentIds = (listOf(id) + recentIds.filterNot { it == id }).take(100)
                prefs.edit()
                    .putString("play_counts", playCounts.entries.joinToString(",") { "${it.key}:${it.value}" })
                    .putString("recent_ids", recentIds.joinToString(","))
                    .apply()
            }
        }
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }
    LaunchedEffect(tracks) { queue = tracks }

    fun toggleFavorite(id: Long) {
        val next = if (favorites.contains(id)) favorites - id else favorites + id
        favorites = next
        PlayerDataStore(context).setFavorite(id, next.contains(id))
    }

    fun playTrack(index: Int, source: List<AudioTrack> = tracks) {
        if (source.isEmpty()) return
        val safeIndex = index.coerceIn(0, source.lastIndex)
        val chosen = source[safeIndex]
        currentIndex = tracks.indexOf(chosen).coerceAtLeast(0)
        hasSelectedTrack = true
        queue = source
        val c = controller
        if (c != null) {
            val mediaItems = source.map { t ->
                MediaItem.Builder().setMediaId(t.id.toString()).setUri(t.uri)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist)
                        .setAlbumTitle(t.album).build()).build()
            }
            c.setMediaItems(mediaItems, safeIndex, 0L)
            c.prepare()
            c.play()
        }
        screen = Screen.NOW_PLAYING
    }

    fun navigate(target: Screen) { screen = target; drawer = false }

    BackHandler(enabled = drawer) { drawer = false }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(palette.bg, palette.surface, palette.bg)))) {
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = screen,
                label = "screen_transition",
                transitionSpec = {
                    (fadeIn(animationSpec = tween(210, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(animationSpec = tween(260, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith
                    (fadeOut(animationSpec = tween(150)) +
                        slideOutHorizontally(animationSpec = tween(210, easing = FastOutSlowInEasing)) { -it / 18 })
                },
                contentKey = { it }
            ) { visibleScreen ->
            when (visibleScreen) {
                Screen.LIBRARY -> LibraryScreen(tracks, libraryTab, { libraryTab = it }, query, { query = it }, palette,
                    favorites, playCounts, recentIds, { id -> toggleFavorite(id) },
                    { index, source -> playTrack(index, source) }, { navigate(Screen.SEARCH) }, { drawer = true }, refreshTracks, audioPermission, requestAudio)
                Screen.NOW_PLAYING -> NowPlayingScreen(trackTitle, trackArtist, activeTrack?.albumArtUri, playingNow, position, duration, palette,
                    onBack = { navigate(Screen.LIBRARY) }, onPlay = { if (playingNow) controller?.pause() else controller?.play() },
                    onNext = { controller?.seekToNextMediaItem() }, onPrevious = { controller?.seekToPreviousMediaItem() },
                    onSeek = { controller?.seekTo(it) }, onLyrics = { navigate(Screen.LYRICS) }, onQueue = { navigate(Screen.QUEUE) },
                    onEq = { navigate(Screen.EQUALIZER) }, favorite = activeTrack?.id?.let { favorites.contains(it) } == true,
                    onFavorite = { activeTrack?.id?.let { id -> toggleFavorite(id) } })
                Screen.LYRICS -> LyricsScreen(trackTitle, trackArtist, activeTrack?.album.orEmpty(), activeTrack?.duration ?: duration, position, palette, { navigate(Screen.NOW_PLAYING) })
                Screen.QUEUE -> QueueScreen(queue, activeTrack, palette, { controller?.clearMediaItems(); queue = emptyList(); hasSelectedTrack = false; isPlaying = false; position = 0L; duration = 0L }, { playTrack(it, queue) }, { navigate(Screen.NOW_PLAYING) })
                Screen.EQUALIZER -> EqualizerScreen(trackTitle, trackArtist, palette, eqOn, { enabled ->
                    eqOn = enabled
                    PlaybackService.setEffectsEnabled(enabled)
                    if (enabled) PlaybackService.applyCustomBands(eqValues, bass.toInt())
                }, advancedEq, { advancedEq = it },
                    bass, { bass = it; if (eqOn) PlaybackService.applyCustomBands(eqValues, it.toInt()) },
                    volume, { volume = it; PlaybackService.setVolumeBoost(it.toInt()) }, eqValues, { values ->
                        eqValues = values
                        if (eqOn) PlaybackService.applyCustomBands(values, bass.toInt())
                    }, { navigate(Screen.NOW_PLAYING) })
                Screen.RECOGNITION -> RecognitionScreen(palette, recognitionStatus, micPermission, requestMic, launchRecognition, { navigate(Screen.HISTORY) })
                Screen.HISTORY -> HistoryScreen(palette, recognitionHistory, clearRecognitionHistory, { navigate(Screen.RECOGNITION) })
                Screen.SEARCH -> SearchScreen(tracks, searchQuery, { searchQuery = it }, palette, { playTrack(it) }, { navigate(Screen.LIBRARY) })
                Screen.THEMES -> ThemeScreen(palette, paletteName, { name -> paletteName = name; prefs.edit().putString("theme", name).apply() }, { navigate(Screen.LIBRARY) })
                Screen.FOLDERS -> SimpleCollectionScreen("Folders", tracks.map { it.folderPath.ifBlank { "Unknown folder" } }.distinct().sorted(), palette, { navigate(Screen.LIBRARY) })
                Screen.PLAYLISTS -> PlaylistManagerScreen(tracks, palette, { source, index -> playTrack(index, source) }, { navigate(Screen.LIBRARY) })
            }
            }
        }
        AnimatedVisibility(
            visible = screen != Screen.NOW_PLAYING,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it / 3 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            MiniPlayer(trackTitle, trackArtist, activeTrack?.albumArtUri, playingNow, position, duration, palette,
                { navigate(Screen.NOW_PLAYING) }, { if (playingNow) controller?.pause() else controller?.play() },
                Modifier)
        }
        /* mini-player visibility is animated above */
        AnimatedVisibility(
            visible = drawer,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 3 },
            exit = fadeOut(tween(140)) + slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 3 }
        ) {
            NavigationDrawer(palette, onClose = { drawer = false }, onNavigate = ::navigate)
        }
    }
}

@Composable
private fun ScreenHeader(title: String, palette: ThemePack, onMenu: (() -> Unit)? = null, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onMenu != null) IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, "Menu", tint = palette.text) }
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = palette.text) }
        Text(title, color = palette.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun LibraryScreen(
    tracks: List<AudioTrack>, selected: String, onSelected: (String) -> Unit, query: String, onQuery: (String) -> Unit,
    p: ThemePack, favorites: Set<Long>, playCounts: Map<Long, Int>, recentIds: List<Long>,
    onFavorite: (Long) -> Unit, onPlay: (Int, List<AudioTrack>) -> Unit,
    onSearch: () -> Unit, onMenu: () -> Unit, onRefresh: () -> Unit, permission: Boolean, requestPermission: () -> Unit
) {
    val tabs = listOf("Songs", "Folders", "Playlists", "Recently Added", "Favorites", "Recently Played", "Most Played")
    val filteredBase = tracks.withIndex().filter { (_, t) ->
        val match = if (selected == "Songs" && (query.contains("/") || query == "Unknown folder")) {
            if (query == "Unknown folder") t.folderPath.isBlank() else t.folderPath.contains(query, true)
        } else "${t.title} ${t.artist} ${t.album} ${t.folderPath}".contains(query, true)
        match && (selected != "Favorites" || favorites.contains(t.id))
    }
    val filtered = when (selected) {
        "Recently Played" -> filteredBase.sortedBy { pair -> recentIds.indexOf(pair.value.id).let { if (it < 0) Int.MAX_VALUE else it } }
        "Most Played" -> filteredBase.sortedByDescending { playCounts[it.value.id] ?: 0 }
        "Songs" -> filteredBase.sortedBy { it.value.title.lowercase() }
        else -> filteredBase
    }
    Column(Modifier.fillMaxSize().padding(bottom = 82.dp)) {
        ScreenHeader("Library", p, onMenu = onMenu, trailing = {
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh", tint = p.muted) }
        })
        OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            placeholder = { Text("Search songs, artists, albums...", color = p.muted) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = p.muted) }, singleLine = true,
            shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.accent, unfocusedBorderColor = p.card, focusedTextColor = p.text, unfocusedTextColor = p.text,
                cursorColor = p.accent, focusedContainerColor = p.surface, unfocusedContainerColor = p.surface))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEach { tab ->
                val active = selected == tab
                val tabWidth by animateDpAsState(if (active) 116.dp else 92.dp, tween(240, easing = FastOutSlowInEasing), label = "library_tab_width")
                val tabHeight by animateDpAsState(if (active) 48.dp else 42.dp, tween(240, easing = FastOutSlowInEasing), label = "library_tab_height")
                Box(Modifier.width(tabWidth).padding(horizontal = 3.dp)
                    .heightIn(min = tabHeight).clip(RoundedCornerShape(11.dp))
                    .background(if (active) Brush.horizontalGradient(listOf(p.accent.copy(.42f), p.second.copy(.30f))) else Brush.linearGradient(listOf(p.surface,p.surface)))
                    .border(if (active) 1.dp else .5.dp, if (active) p.accent else p.card, RoundedCornerShape(11.dp))
                    .clickable { onSelected(tab) }.padding(horizontal = 6.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center) {
                    Text(tab, color = if (active) p.text else p.muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = if (active) 11.sp else 10.sp, lineHeight = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when(selected) { "Songs" -> "YOUR MUSIC"; "Recently Added" -> "LATEST TRACKS"; "Most Played" -> "TOP PLAYED"; else -> selected.uppercase() },
                color = p.muted, fontSize = 10.sp, letterSpacing = 1.8.sp, modifier = Modifier.weight(1f))
            Text("${filtered.size} tracks", color = p.muted, fontSize = 11.sp)
        }
        if (!permission) EmptyPanel("Access your music", "Allow audio access to scan songs stored on this device.", p, "Grant access", requestPermission)
        else if (selected == "Folders") {
            val groups = tracks.map { it.folderPath.ifBlank { "Unknown folder" } }.distinct().sorted()
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(groups) { group ->
                    Row(Modifier.fillMaxWidth().clickable { onQuery(group); onSelected("Songs") }
                        .padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, null, tint = p.accent)
                        Text(group, color = p.text, modifier = Modifier.padding(start = 12.dp).weight(1f))
                        Text("${tracks.count { if (group == "Unknown folder") it.folderPath.isBlank() else it.folderPath == group }}", color=p.muted, fontSize=11.sp)
                        Icon(Icons.Default.ChevronRight, null, tint = p.muted)
                    }
                }
            }
        }
        else if (selected == "Playlists") {
            PlaylistManagerScreen(tracks, p, { source, index -> onPlay(index, source) }, { onSelected("Songs") })
        }
        else if (filtered.isEmpty()) EmptyPanel("No music found", "Add audio files to your device or change your search.", p, "Refresh library", onRefresh)
        else LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(filtered, key = { it.value.id }) { pair ->
                val track = pair.value
                TrackRow(track, p, favorites.contains(track.id), { onFavorite(track.id) }, { onPlay(pair.index, tracks) })
            }
        }
    }
}

@Composable
private fun TrackRow(track: AudioTrack, p: ThemePack, favorite: Boolean, onFavorite: () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().animateContentSize(tween(180, easing = FastOutSlowInEasing))
        .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(p.accent.copy(.5f),p.second.copy(.35f)))), contentAlignment = Alignment.Center) {
            if (track.albumArtUri != null) AsyncImage(model=track.albumArtUri, contentDescription="Album art", modifier=Modifier.fillMaxSize())
            else Icon(Icons.Default.MusicNote, null, tint = p.text, modifier = Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(track.title, color = p.text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = p.muted, fontSize = 12.sp, maxLines = 1)
        }
        Text(formatDuration(track.duration), color = p.muted, fontSize = 11.sp)
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (favorite) p.accent else p.muted) }
        IconButton(onClick = onClick) { Icon(Icons.Default.PlayArrow, "Play", tint = p.text) }
    }
}

@Composable
private fun NowPlayingScreen(
    title: String, artist: String, artUri: android.net.Uri?, playing: Boolean, position: Long, duration: Long, p: ThemePack,
    onBack: () -> Unit, onPlay: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit, onSeek: (Long) -> Unit,
    onLyrics: () -> Unit, onQueue: () -> Unit, onEq: () -> Unit, favorite: Boolean, onFavorite: () -> Unit
) {
    val artPulse by rememberInfiniteTransition(label = "now_playing_art_pulse").animateFloat(
        initialValue = 1f, targetValue = 1.012f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "art_pulse"
    )
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(p.bg,p.surface,p.bg))).pointerInput(Unit) {
        var dragDistance = 0f
        detectVerticalDragGestures(onVerticalDrag = { _, amount -> dragDistance += amount }, onDragEnd = { if (dragDistance > 90f) onBack(); dragDistance = 0f }, onDragCancel = { dragDistance = 0f })
    }.padding(horizontal = 22.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.KeyboardArrowDown, "Collapse", tint = p.text, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.weight(1f))
            Text("NOW PLAYING", color = p.accent, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onQueue) { Icon(Icons.Default.QueueMusic, "Playing queue", tint = p.text) }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp)
            .graphicsLayer {
                val pulse = if (playing) artPulse else 1f
                scaleX = pulse; scaleY = pulse
            }
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.linearGradient(listOf(p.accent.copy(.42f),p.second.copy(.35f),p.card))), contentAlignment = Alignment.Center) {
            if (artUri != null) AsyncImage(model=artUri, contentDescription="Album art", modifier=Modifier.fillMaxSize())
            else Icon(Icons.Default.Album, null, tint = p.text.copy(.9f), modifier = Modifier.size(130.dp))
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(artist, color = p.muted, fontSize = 14.sp)
            }
            IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "Favorite", tint = if (favorite) p.accent else p.muted) }
        }
        Slider(value = if (duration > 0) position.toFloat().coerceIn(0f,duration.toFloat()) else 0f,
            onValueChange = { onSeek(it.toLong()) }, valueRange = 0f..(duration.coerceAtLeast(1L).toFloat()),
            colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.card))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(position), color = p.muted, fontSize = 11.sp)
            Text(formatDuration(duration), color = p.muted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onLyrics) { Icon(Icons.Default.Subtitles, "Lyrics", tint = p.accent, modifier = Modifier.size(25.dp)) }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, "Previous", tint = p.text, modifier = Modifier.size(34.dp)) }
            Box(Modifier.size(68.dp).clip(CircleShape).background(Brush.linearGradient(listOf(p.accent,p.second))).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play pause", tint = Color.White, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, "Next", tint = p.text, modifier = Modifier.size(34.dp)) }
            IconButton(onClick = onEq) { Icon(Icons.Default.Equalizer, "Equalizer", tint = p.accent, modifier = Modifier.size(25.dp)) }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun MiniPlayer(title: String, artist: String, artUri: android.net.Uri?, playing: Boolean, position: Long, duration: Long, p: ThemePack,
                       onOpen: () -> Unit, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(
        targetValue = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing), label = "mini_player_progress"
    )
    Column(modifier.fillMaxWidth().animateContentSize(tween(220, easing = FastOutSlowInEasing))
        .padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(18.dp))
        .background(p.surface.copy(.98f)).border(1.dp,p.card,RoundedCornerShape(18.dp))) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(p.accent,p.second))), contentAlignment = Alignment.Center) {
                if (artUri != null) AsyncImage(model=artUri, contentDescription="Album art", modifier=Modifier.fillMaxSize())
                else Icon(Icons.Default.MusicNote, null, tint = Color.White)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(title, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("$artist  ·  ${formatDuration(position)} / ${formatDuration(duration)}", color = p.muted, fontSize = 10.sp, maxLines = 1)
            }
            IconButton(onClick = onPlay) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play pause", tint = p.text) }
        }
        LinearProgressIndicator(progress = { progress },
            modifier = Modifier.fillMaxWidth().height(2.dp), color = p.accent, trackColor = p.card)
    }
}

@Composable
private fun LyricsScreen(title: String, artist: String, album: String, duration: Long, position: Long, p: ThemePack, onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { LyricsRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var result by remember(title, artist) { mutableStateOf<LyricsResult?>(null) }
    var translated by remember(title, artist) { mutableStateOf<String?>(null) }
    var loading by remember(title, artist) { mutableStateOf(false) }
    var translating by remember(title, artist) { mutableStateOf(false) }
    var error by remember(title, artist) { mutableStateOf<String?>(null) }
    var translationError by remember(title, artist) { mutableStateOf<String?>(null) }

    LaunchedEffect(title, artist, album, duration) {
        loading = true
        error = null
        result = null
        try { result = repository.find(title, artist, album, duration) }
        catch (e: Exception) { error = e.message ?: "Lyrics could not be loaded. Check your internet connection." }
        finally { loading = false }
    }
    val lines = result?.lines().orEmpty()
    val activeLine = lines.indexOfLast { it.timeMs != null && it.timeMs <= position }.coerceAtLeast(0)
    Column(Modifier.fillMaxSize().padding(bottom = 84.dp)) {
        ScreenHeader("Lyrics", p, onBack = onBack)
        Surface(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clickable(onClick = onBack), color = p.surface, shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Album, null, tint = p.accent, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(title,color=p.text,fontWeight=FontWeight.Bold); Text(artist,color=p.muted,fontSize=12.sp) }
                Text("NOW PLAYING",color=p.accent,fontSize=9.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=10.dp), verticalAlignment=Alignment.CenterVertically) {
            Text(when { result?.cached == true -> "SAVED OFFLINE"; result != null -> "ONLINE LYRICS · ${result?.source}"; else -> "ONLINE-FIRST SEARCH" }, color=p.muted, fontSize=9.sp, modifier=Modifier.weight(1f))
            TextButton(enabled = result != null && !translating, onClick = {
                val current = result ?: return@TextButton
                translating = true
                translationError = null
                scope.launch {
                    try { translated = repository.translateToPersian(current.plainLyrics.ifBlank { current.lines().joinToString("\n") { it.text } }) }
                    catch (e: Exception) { translationError = e.message ?: "Translation is unavailable right now." }
                    finally { translating = false }
                }
            }) { Text(if (translating) "Translating…" else if (translated != null) "Translate again" else "Persian translation", color=p.accent) }
        }
        Text("Optional machine translation uses an external service and may be limited or unavailable.", color=p.muted, fontSize=9.sp, modifier=Modifier.padding(horizontal=20.dp))
        when {
            loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment=Alignment.Center) { CircularProgressIndicator(color=p.accent) }
            result == null -> Column(Modifier.fillMaxWidth().weight(1f).padding(28.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) {
                Icon(Icons.Default.SubtitlesOff, null, tint=p.accent, modifier=Modifier.size(42.dp))
                Spacer(Modifier.height(12.dp))
                Text("Lyrics not found", color=p.text, fontWeight=FontWeight.Bold, fontSize=18.sp)
                Text(error ?: "No verified lyrics are available for this track.", color=p.muted, fontSize=12.sp, textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                Text("Lyrics are not invented when a provider has no match.", color=p.muted, fontSize=10.sp, modifier=Modifier.padding(top=10.dp))
            }
            else -> {
                val lyricListState = rememberLazyListState()
                LaunchedEffect(activeLine, lines.size) {
                    if (lines.isNotEmpty() && lines.any { it.timeMs != null }) lyricListState.animateScrollToItem(activeLine.coerceIn(0, lines.lastIndex))
                }
                LazyColumn(state=lyricListState, modifier=Modifier.fillMaxSize().padding(horizontal=22.dp), horizontalAlignment=Alignment.CenterHorizontally, contentPadding=PaddingValues(bottom=24.dp)) {
                    if (lines.isEmpty()) item { Text("No lyric text was provided.", color=p.muted, modifier=Modifier.padding(24.dp)) }
                    itemsIndexed(lines) { index, line ->
                        Text(line.text, color=if (line.timeMs != null && index == activeLine) Color(0xFFFFD54F) else p.text.copy(if (line.timeMs == null) 0.92f else 0.68f),
                            fontSize=if (index == activeLine && line.timeMs != null) 19.sp else 16.sp,
                            fontWeight=if (index == activeLine && line.timeMs != null) FontWeight.Bold else FontWeight.Medium,
                            textAlign=androidx.compose.ui.text.style.TextAlign.Center,
                            modifier=Modifier.fillMaxWidth().padding(vertical=9.dp))
                    }
                    if (result?.syncedLyrics.isNullOrBlank()) item { Text("This source has no timed LRC. Lyrics are displayed as plain text; karaoke sync is unavailable for this track.", color=p.muted, fontSize=10.sp, textAlign=androidx.compose.ui.text.style.TextAlign.Center, modifier=Modifier.padding(vertical=14.dp)) }
                    if (translationError != null) item { Text(translationError!!, color=p.muted, fontSize=11.sp, modifier=Modifier.padding(top=12.dp)) }
                    translated?.let { fa ->
                        item {
                            HorizontalDivider(color=p.card, modifier=Modifier.padding(vertical=14.dp))
                            Text("فارسی", color=p.accent, fontWeight=FontWeight.Bold, fontSize=16.sp)
                            Text(fa, color=p.text, fontSize=15.sp, textAlign=androidx.compose.ui.text.style.TextAlign.Center, modifier=Modifier.fillMaxWidth().padding(top=10.dp))
                            Text("Machine translation · verify meaning and availability", color=p.muted, fontSize=9.sp, modifier=Modifier.padding(top=10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueScreen(queue: List<AudioTrack>, current: AudioTrack?, p: ThemePack, onClear: () -> Unit, onPlay: (Int) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(bottom = 82.dp)) {
        ScreenHeader("Playing Queue", p, onBack = onBack, trailing = { TextButton(onClick = onClear) { Text("Clear", color = p.accent) } })
        Text("${queue.size} tracks · Playing next", color = p.muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
        if (queue.isEmpty()) EmptyPanel("Queue is empty", "Choose a song from your library to start playing.", p, "Back to Library", onBack)
        else LazyColumn { items(queue, key = { it.id }) { t ->
            Row(Modifier.fillMaxWidth().clickable { onPlay(queue.indexOf(t)) }.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.DragHandle, null, tint = p.muted)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(t.title,color=p.text,fontWeight=FontWeight.SemiBold); Text(t.artist,color=p.muted,fontSize=12.sp) }
                if (t.id == current?.id) Text("NOW",color=p.accent,fontSize=10.sp)
                Text(formatDuration(t.duration),color=p.muted,fontSize=11.sp)
            }
        } }
    }
}

@Composable
private fun EqualizerScreen(
    title: String, artist: String, p: ThemePack, enabled: Boolean, onEnabled: (Boolean) -> Unit,
    advanced: Boolean, onAdvanced: (Boolean) -> Unit, bass: Float, onBass: (Float) -> Unit,
    volume: Float, onVolume: (Float) -> Unit, values: List<Float>, onValues: (List<Float>) -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(bottom = 20.dp).verticalScroll(rememberScrollState())) {
        ScreenHeader(if (advanced) "31-Band Equalizer" else "Equalizer", p, onBack = onBack)
        Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onBack), color = p.surface, shape = RoundedCornerShape(18.dp)) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Album, null, tint = p.accent, modifier = Modifier.size(34.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) { Text(title,color=p.text,fontWeight=FontWeight.Bold); Text(artist,color=p.muted,fontSize=11.sp) }
                Icon(Icons.Default.PlayCircle, null, tint = p.accent)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("EQUALIZER", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = onEnabled, colors = SwitchDefaults.colors(checkedThumbColor = p.accent, checkedTrackColor = p.accent.copy(.35f)))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Flat","Bass","Vocal","Rock").forEach { preset ->
                Surface(Modifier.weight(1f).clickable {
                    onValues(expandSevenBandPreset(when(preset) { "Bass" -> listOf(8f,6f,3f,0f,0f,1f,2f); "Vocal" -> listOf(-3f,-1f,3f,5f,4f,1f,0f); "Rock" -> listOf(5f,3f,-1f,2f,4f,5f,4f); else -> List(7){0f} }))
                }, color = p.card, shape = RoundedCornerShape(12.dp)) { Text(preset, color=p.text, fontSize=11.sp, modifier=Modifier.padding(vertical=12.dp).fillMaxWidth(), textAlign=androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
        val labels = if (advanced) listOf("25","31","40","50","63","80","100","125","160","200","250","315","400","500","630","800","1k","1.25k","1.6k","2k","2.5k","3.15k","4k","5k","6.3k","8k","10k","12.5k","16k","20k","22k") else listOf("60","150","400","1k","2.4k","6k","15k")
        val indices = if (advanced) (0 until 31).toList() else listOf(0,5,10,15,20,25,30)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            indices.forEachIndexed { index, bandIndex ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(38.dp)) {
                    Box(Modifier.height(190.dp).width(36.dp), contentAlignment = Alignment.Center) {
                        Slider(value = values.getOrElse(bandIndex) { 0f },
                            onValueChange = { v -> onValues(values.toMutableList().also { while (it.size < 31) it.add(0f); it[bandIndex] = v }) },
                            valueRange = -12f..12f,
                            modifier = Modifier.width(180.dp).height(32.dp).graphicsLayer { rotationZ = -90f })
                    }
                    Text(labels.getOrElse(index) { "${index + 1}" }, color=p.muted, fontSize=8.sp, maxLines=1)
                }
            }
        }
        Text("Bass Boost  ${bass.toInt()}%", color=p.text, modifier=Modifier.padding(horizontal=20.dp))
        Slider(value=bass,onValueChange=onBass,valueRange=0f..100f,modifier=Modifier.padding(horizontal=16.dp),colors=SliderDefaults.colors(thumbColor=p.accent,activeTrackColor=p.accent))
        Text("Volume Boost  ${volume.toInt()}%", color=p.text, modifier=Modifier.padding(horizontal=20.dp))
        Text("Uses Android LoudnessEnhancer when supported; high levels may cause distortion.", color=p.muted, fontSize=10.sp, modifier=Modifier.padding(horizontal=20.dp))
        Slider(value=volume,onValueChange=onVolume,valueRange=50f..150f,modifier=Modifier.padding(horizontal=16.dp),colors=SliderDefaults.colors(thumbColor=p.accent,activeTrackColor=p.accent))
        if (advanced) Text("Your phone's audio engine may expose fewer hardware bands; 31 controls are mapped to the bands supported by the device.", color=p.muted, fontSize=10.sp, modifier=Modifier.padding(horizontal=20.dp, vertical=8.dp))
        OutlinedButton(onClick={onAdvanced(!advanced)},modifier=Modifier.fillMaxWidth().padding(horizontal=18.dp),colors=ButtonDefaults.outlinedButtonColors(contentColor=p.accent)) {
            Text(if (advanced) "BACK TO 7-BAND EQUALIZER" else "ADVANCED · 31-BAND EQUALIZER  ↗")
        }
    }
}

@Composable
private fun RecognitionScreen(p: ThemePack, message: String, permission: Boolean, requestMic: () -> Unit, onListen: () -> Unit, onHistory: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(bottom = 84.dp)) {
        ScreenHeader("Music Recognition", p, onBack = onHistory)
        Spacer(Modifier.height(26.dp))
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment=Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally, modifier=Modifier.padding(28.dp)) {
                Box(Modifier.size(170.dp).clip(CircleShape).background(Brush.radialGradient(listOf(p.accent.copy(.38f),p.second.copy(.12f),p.bg))),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.GraphicEq,null,tint=p.accent,modifier=Modifier.size(82.dp))
                }
                Spacer(Modifier.height(28.dp))
                Text("Discover what’s playing",color=p.text,fontSize=22.sp,fontWeight=FontWeight.Bold)
                Text("Identify music playing nearby, then share the result back to OverPlayer to keep your history in one place.",color=p.muted,fontSize=13.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(22.dp))
                Button(onClick={ if(!permission) requestMic() else onListen() },colors=ButtonDefaults.buttonColors(containerColor=p.accent,contentColor=Color.White),shape=RoundedCornerShape(18.dp)) {
                    Icon(Icons.Default.Mic,null); Spacer(Modifier.width(8.dp)); Text(if(permission) "Identify with installed app" else "Allow microphone")
                }
                Spacer(Modifier.height(12.dp))
                Text(message,color=p.muted,fontSize=11.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                TextButton(onClick=onHistory) { Text("Recognition History",color=p.accent) }
                Text("Shazam is preferred. Google app is used when Shazam is not installed. Results are saved when shared to OverPlayer.",color=p.muted,fontSize=10.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun HistoryScreen(p: ThemePack, records: List<RecognitionRecord>, onClear: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(bottom=84.dp)) {
        ScreenHeader("Recognition History",p,onBack=onBack, trailing = {
            if (records.isNotEmpty()) TextButton(onClick=onClear) { Text("Clear", color=p.accent) }
        })
        if (records.isEmpty()) {
            EmptyPanel("No recognized tracks yet","After Shazam or Google identifies a song, share its result and choose OverPlayer. It will be saved here on this device.",p,"Back",onBack)
        } else {
            LazyColumn(contentPadding=PaddingValues(start=16.dp,end=16.dp,top=8.dp,bottom=18.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(records, key={it.id}) { record ->
                    Surface(color=p.surface,shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(record.title,color=p.text,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                            Text(record.details,color=p.muted,fontSize=12.sp)
                            Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT).format(java.util.Date(record.timestamp)),color=p.accent,fontSize=10.sp)
                            if (record.sharedText.isNotBlank()) Text(record.sharedText,color=p.muted,fontSize=10.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(tracks: List<AudioTrack>, query: String, onQuery: (String)->Unit, p: ThemePack, onPlay:(Int)->Unit,onBack:()->Unit) {
    Column(Modifier.fillMaxSize().padding(bottom=84.dp)) {
        ScreenHeader("Search",p,onBack=onBack)
        OutlinedTextField(query,onQuery,modifier=Modifier.fillMaxWidth().padding(horizontal=18.dp),placeholder={Text("Songs, artists, albums",color=p.muted)},leadingIcon={Icon(Icons.Default.Search,null,tint=p.muted)},singleLine=true,
            colors=OutlinedTextFieldDefaults.colors(focusedTextColor=p.text,unfocusedTextColor=p.text,focusedBorderColor=p.accent,unfocusedBorderColor=p.card))
        val found=tracks.withIndex().filter{"${it.value.title} ${it.value.artist} ${it.value.album}".contains(query,true)}
        LazyColumn { items(found,key={it.value.id}) { pair -> TrackRow(pair.value,p,false,{}, {onPlay(pair.index)}) } }
    }
}

@Composable
private fun ThemeScreen(p: ThemePack, selected: String, onSelect:(String)->Unit, onBack:()->Unit) {
    Column(Modifier.fillMaxSize().padding(bottom=24.dp)) {
        ScreenHeader("Choose your vibe",p,onBack=onBack)
        Text("PERSONALIZE YOUR OVERPLAYER",color=p.muted,fontSize=10.sp,letterSpacing=1.6.sp,modifier=Modifier.padding(horizontal=20.dp,vertical=4.dp))
        LazyColumn(contentPadding=PaddingValues(14.dp)) {
            items(themes.chunked(2)) { pair ->
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth().padding(vertical=5.dp)) {
                    pair.forEach { theme ->
                        Surface(Modifier.weight(1f).clickable { onSelect(theme.name) }.border(if(selected==theme.name) 2.dp else 1.dp,if(selected==theme.name) theme.accent else p.card,RoundedCornerShape(16.dp)),
                            color=theme.surface,shape=RoundedCornerShape(16.dp)) {
                            Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(theme.accent,theme.second))))
                                Text(theme.name,color=theme.text,fontWeight=FontWeight.SemiBold,fontSize=12.sp,modifier=Modifier.padding(start=10.dp).weight(1f))
                                if(selected==theme.name) Icon(Icons.Default.CheckCircle,null,tint=theme.accent)
                            }
                        }
                    }
                    if(pair.size==1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NavigationDrawer(p: ThemePack, onClose:()->Unit, onNavigate:(Screen)->Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(.55f)).clickable(onClick=onClose)) {
        Column(Modifier.fillMaxHeight().fillMaxWidth(.56f).background(p.surface).clickable {}.padding(20.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(p.accent,p.second))),contentAlignment=Alignment.Center) { Icon(Icons.Default.GraphicEq,null,tint=Color.White) }
                Column(Modifier.padding(start=12.dp).weight(1f)) { Text("OverPlayer",color=p.text,fontSize=20.sp,fontWeight=FontWeight.Bold); Text("YOUR MUSIC. YOUR VIBE.",color=p.muted,fontSize=9.sp,letterSpacing=1.2.sp) }
            }
            Spacer(Modifier.height(22.dp))
            val entries=listOf(
                "Now Playing" to Screen.NOW_PLAYING,"Library" to Screen.LIBRARY,"Lyrics" to Screen.LYRICS,
                "Playing Queue" to Screen.QUEUE,"Equalizer" to Screen.EQUALIZER,"Music Recognition" to Screen.RECOGNITION,
                "Recognition History" to Screen.HISTORY,"Theme" to Screen.THEMES
            )
            entries.forEach { (label,target) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onNavigate(target) }.padding(horizontal=12.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(when(target){Screen.NOW_PLAYING->Icons.Default.PlayCircle;Screen.LIBRARY->Icons.Default.LibraryMusic;Screen.LYRICS->Icons.Default.Subtitles;Screen.QUEUE->Icons.Default.QueueMusic;Screen.EQUALIZER->Icons.Default.Equalizer;Screen.RECOGNITION->Icons.Default.GraphicEq;Screen.HISTORY->Icons.Default.History;else->Icons.Default.Palette},null,tint=p.accent)
                    Text(label,color=p.text,fontWeight=FontWeight.Medium,modifier=Modifier.padding(start=14.dp))
                }
            }
        }
    }
}

@Composable
private fun PlaylistManagerScreen(tracks: List<AudioTrack>, p: ThemePack, onPlay: (List<AudioTrack>, Int) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { PlayerDataStore(context) }
    var playlists by remember { mutableStateOf(store.playlists()) }
    var selected by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showAddTracks by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val currentIds = selected?.let { playlists[it].orEmpty() }.orEmpty()
    val currentTracks = tracks.filter { currentIds.contains(it.id) }
    Column(Modifier.fillMaxSize().padding(bottom=84.dp)) {
        ScreenHeader(if (selected == null) "Playlists" else selected!!, p, onBack = { if (selected != null) selected = null else onBack() }, trailing = {
            if (selected == null) TextButton(onClick={ showCreate = true }) { Text("New +", color=p.accent) }
            else TextButton(onClick={ showAddTracks = true }) { Text("Add songs +", color=p.accent) }
        })
        if (selected == null) {
            if (playlists.isEmpty()) EmptyPanel("No playlists yet", "Create a playlist, then add songs from your device library.", p, "Create playlist", { showCreate = true })
            else LazyColumn(contentPadding=PaddingValues(bottom=20.dp)) {
                items(playlists.keys.sorted(), key={it}) { playlist ->
                    Row(Modifier.fillMaxWidth().clickable { selected = playlist }.padding(horizontal=18.dp, vertical=13.dp), verticalAlignment=Alignment.CenterVertically) {
                        Icon(Icons.Default.PlaylistPlay, null, tint=p.accent, modifier=Modifier.size(30.dp))
                        Column(Modifier.weight(1f).padding(horizontal=12.dp)) { Text(playlist, color=p.text, fontWeight=FontWeight.SemiBold); Text("${playlists[playlist]?.size ?: 0} songs", color=p.muted, fontSize=11.sp) }
                        IconButton(onClick={ store.deletePlaylist(playlist); playlists=store.playlists() }) { Icon(Icons.Default.DeleteOutline, null, tint=p.muted) }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
                Text("${currentTracks.size} songs", color=p.muted, modifier=Modifier.weight(1f))
                TextButton(enabled=currentTracks.isNotEmpty(), onClick={ if (currentTracks.isNotEmpty()) onPlay(currentTracks, 0) }) { Text("Play playlist", color=p.accent) }
            }
            LazyColumn(contentPadding=PaddingValues(bottom=20.dp)) {
                items(currentTracks, key={it.id}) { track ->
                    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(track.title, color=p.text, fontWeight=FontWeight.Medium); Text(track.artist, color=p.muted, fontSize=11.sp) }
                        IconButton(onClick={ onPlay(currentTracks, currentTracks.indexOf(track)) }) { Icon(Icons.Default.PlayArrow, null, tint=p.accent) }
                        IconButton(onClick={ val updated=currentIds.filterNot { it==track.id }; store.savePlaylist(selected!!,updated); playlists=store.playlists() }) { Icon(Icons.Default.RemoveCircleOutline, null, tint=p.muted) }
                    }
                }
            }
        }
    }
    if (showCreate) AlertDialog(onDismissRequest={showCreate=false}, title={Text("Create playlist")}, text={ OutlinedTextField(value=name,onValueChange={name=it},singleLine=true,label={Text("Playlist name")}) },
        confirmButton={ TextButton(onClick={ val clean=name.trim(); if(clean.isNotEmpty() && !playlists.containsKey(clean)){store.savePlaylist(clean, emptyList());playlists=store.playlists();name="";showCreate=false} }) { Text("Create") } },
        dismissButton={ TextButton(onClick={showCreate=false}) { Text("Cancel") } })
    if (showAddTracks && selected != null) AlertDialog(onDismissRequest={showAddTracks=false}, title={Text("Add songs")}, text={
        LazyColumn(Modifier.heightIn(max=420.dp)) {
            items(tracks.filterNot { currentIds.contains(it.id) }, key={it.id}) { track ->
                Row(Modifier.fillMaxWidth().clickable { store.savePlaylist(selected!!, currentIds + track.id); playlists=store.playlists() }.padding(vertical=8.dp), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(track.title, maxLines=1); Text(track.artist, color=p.muted, fontSize=10.sp) }
                    Icon(Icons.Default.AddCircleOutline, null, tint=p.accent)
                }
            }
        }
    }, confirmButton={ TextButton(onClick={showAddTracks=false}) { Text("Done") } })
}

@Composable
private fun SimpleCollectionScreen(title:String, entries:List<String>, p:ThemePack,onBack:()->Unit) {
    Column(Modifier.fillMaxSize().padding(bottom=84.dp)) {
        ScreenHeader(title,p,onBack=onBack)
        entries.forEach { entry -> Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically) {
            Icon(Icons.Default.Folder,tint=p.accent,contentDescription=null)
            Text(entry,color=p.text,modifier=Modifier.padding(start=12.dp))
        } }
    }
}

@Composable
private fun EmptyPanel(title:String,body:String,p:ThemePack,action:String,onAction:()->Unit) {
    Column(Modifier.fillMaxWidth().padding(30.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Icon(Icons.Default.LibraryMusic,null,tint=p.accent,modifier=Modifier.size(46.dp))
        Spacer(Modifier.height(12.dp))
        Text(title,color=p.text,fontWeight=FontWeight.Bold,fontSize=17.sp)
        Text(body,color=p.muted,fontSize=12.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center,modifier=Modifier.padding(top=6.dp))
        Spacer(Modifier.height(12.dp))
        TextButton(onClick=onAction){Text(action,color=p.accent)}
    }
}

private fun expandSevenBandPreset(values: List<Float>): List<Float> {
    if (values.size != 7) return List(31) { 0f }
    return List(31) { index ->
        val scaled = index / 5f
        val low = scaled.toInt().coerceIn(0, 6)
        val high = (low + 1).coerceAtMost(6)
        val fraction = scaled - low
        values[low] * (1f - fraction) + values[high] * fraction
    }
}

private fun formatDuration(ms: Long): String {
    val total=(ms.coerceAtLeast(0L)/1000L).toInt()
    return "%d:%02d".format(total/60,total%60)
}
