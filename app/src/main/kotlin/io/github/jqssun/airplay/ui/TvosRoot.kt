package io.github.jqssun.airplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import io.github.jqssun.airplay.Prefs
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.service.AirPlayService.ServerState
import io.github.jqssun.airplay.ui.tvos.CoverColors
import io.github.jqssun.airplay.ui.tvos.PhotoBackdropState
import io.github.jqssun.airplay.ui.tvos.TvosButton
import io.github.jqssun.airplay.ui.tvos.VinylStyle
import io.github.jqssun.airplay.ui.tvos.extractCoverColors
import io.github.jqssun.airplay.ui.tvos.softBlur
import io.github.jqssun.airplay.update.AppUpdater
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlin.random.Random
import io.github.jqssun.airplay.ui.tvos.TvosColors
import io.github.jqssun.airplay.ui.tvos.TvosHomeScreen
import io.github.jqssun.airplay.ui.tvos.TvosHomeState
import io.github.jqssun.airplay.ui.tvos.TvosNowPlayingScreen
import io.github.jqssun.airplay.ui.tvos.TvosNowPlayingState
import io.github.jqssun.airplay.ui.tvos.TvosPanelScreen
import io.github.jqssun.airplay.ui.tvos.TvosPinOverlay
import io.github.jqssun.airplay.ui.tvos.TvosReceiverStatus
import io.github.jqssun.airplay.ui.tvos.TvosStatusPill
import io.github.jqssun.airplay.ui.tvos.TvosType
import io.github.jqssun.airplay.viewmodel.LocalNetworkAccess
import io.github.jqssun.airplay.viewmodel.MainViewModel
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class TvosPage { HOME, NOW_PLAYING, SETTINGS, DIAGNOSTICS }

/**
 * TV-only shell: replaces the phone layout (bottom tabs, preview card) with
 * full-screen, remote-first pages styled after tvOS. Mirroring and video playback
 * still use the shared renderers.
 */
@Composable
fun TvosRoot(
    viewModel: MainViewModel,
    video: @Composable () -> Unit,
    fullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onLocalNetwork: () -> Unit,
) {
    val context = LocalContext.current
    val serverState by viewModel.serverState.collectAsState()
    val localNetwork by viewModel.localNetwork.collectAsState()
    val connections by viewModel.connectionCount.collectAsState()
    val mirroringActive by viewModel.mirroringActive.collectAsState()
    val audioOnly by viewModel.audioOnly.collectAsState()
    val pin by viewModel.pinCode.collectAsState()
    val serverName by viewModel.pref(Prefs.SERVER_NAME).collectAsState()
    val update by AppUpdater.state.collectAsState()

    val grant = serverState != ServerState.RUNNING && localNetwork != LocalNetworkAccess.GRANTED
    val status = when {
        grant -> TvosReceiverStatus.NEEDS_PERMISSION
        serverState == ServerState.ERROR -> TvosReceiverStatus.ERROR
        serverState == ServerState.STOPPED -> TvosReceiverStatus.STOPPED
        connections == 0 -> TvosReceiverStatus.READY
        mirroringActive -> TvosReceiverStatus.MIRRORING
        audioOnly -> TvosReceiverStatus.PLAYING_AUDIO
        else -> TvosReceiverStatus.CONNECTING
    }

    var page by rememberSaveable { mutableStateOf(TvosPage.HOME) }
    // music takes over the screen on its own, like on Apple TV, and gives it back when it ends
    LaunchedEffect(status) {
        if (status == TvosReceiverStatus.PLAYING_AUDIO && page == TvosPage.HOME) page = TvosPage.NOW_PLAYING
        if (status != TvosReceiverStatus.PLAYING_AUDIO && page == TvosPage.NOW_PLAYING) page = TvosPage.HOME
    }
    LaunchedEffect(Unit) { AppUpdater.autoCheck(context) }

    var address by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            address = withContext(Dispatchers.IO) { localIpv4() }
            delay(15_000)
        }
    }
    // kept here so the photo doesn't restart after a trip to Settings
    val backdrop = remember { PhotoBackdropState() }

    if (fullscreen) {
        TvosMirrorScreen(viewModel, video, onExit = { onFullscreenChange(false) })
    } else {
        AnimatedContent(
            targetState = page,
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            label = "tvosPage"
        ) { p ->
            when (p) {
                TvosPage.HOME -> TvosHomeScreen(
                    state = TvosHomeState(
                        serverName = serverName,
                        status = status,
                        permissionNeedsSettings = localNetwork == LocalNetworkAccess.SETTINGS,
                        update = update,
                    ),
                    backdrop = backdrop,
                    onStart = viewModel::startServer,
                    onStop = viewModel::stopServer,
                    onGrant = onLocalNetwork,
                    onShowScreen = { onFullscreenChange(true) },
                    onShowNowPlaying = { page = TvosPage.NOW_PLAYING },
                    onSettings = { page = TvosPage.SETTINGS },
                    onInstallUpdate = { AppUpdater.install(context) },
                )
                TvosPage.NOW_PLAYING -> TvosNowPlayingRoute(viewModel, onBack = { page = TvosPage.HOME })
                TvosPage.SETTINGS -> TvosPanelScreen(
                    title = stringResource(R.string.tvos_btn_settings),
                    subtitle = serverName,
                    icon = Icons.Rounded.Settings,
                    onBack = { page = TvosPage.HOME }
                ) {
                    SettingsScreen(
                        viewModel,
                        onDiagnostics = { page = TvosPage.DIAGNOSTICS },
                        updates = if (AppUpdater.enabled) {
                            {
                                TvUpdateRows(
                                    state = update,
                                    onCheck = { AppUpdater.check(context) },
                                    onInstall = { AppUpdater.install(context) }
                                )
                            }
                        } else null
                    )
                }
                TvosPage.DIAGNOSTICS -> TvosPanelScreen(
                    title = stringResource(R.string.tvos_btn_diagnostics),
                    subtitle = address,
                    icon = Icons.Rounded.Info,
                    onBack = { page = TvosPage.SETTINGS }
                ) {
                    TvosLogs(viewModel)
                }
            }
        }
    }

    pin?.let { code -> TvosPinOverlay(pin = code, onDismiss = { viewModel.dismissPin() }) }
}

/** Mirrored screen, edge to edge. A small capsule says where the picture comes from, then gets out of the way. */
@Composable
private fun TvosMirrorScreen(
    viewModel: MainViewModel,
    video: @Composable () -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)
    val sender by viewModel.senderName.collectAsState()
    val debugEnabled by viewModel.pref(Prefs.DEBUG_ENABLED).collectAsState()
    val debugInfo by viewModel.debugInfo.collectAsState()
    var infoTick by remember { mutableIntStateOf(0) }
    var showInfo by remember { mutableStateOf(true) }
    LaunchedEffect(infoTick, sender) {
        showInfo = true
        delay(4_000)
        showInfo = false
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocusUntilLanded(attempts = 20) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                // any remote key except Back brings the info capsule back
                if (e.type == KeyEventType.KeyDown && e.key != Key.Back) infoTick++
                false
            },
        contentAlignment = Alignment.Center
    ) {
        video()
        AnimatedVisibility(
            visible = showInfo,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp)
        ) {
            val label = if (sender.isNotEmpty()) {
                stringResource(R.string.tvos_mirroring_from, sender)
            } else {
                stringResource(R.string.tvos_mirroring_generic)
            }
            TvosStatusPill(text = label, dot = TvosColors.Green)
        }
        if (debugEnabled) {
            DebugOverlay(debugInfo, Modifier.align(Alignment.TopStart).padding(16.dp))
        }
    }
}

private val VINYL_ORDER = VinylStyle.entries

@Composable
private fun TvosNowPlayingRoute(viewModel: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val track by viewModel.trackInfo.collectAsState()
    val trackDuration by rememberUpdatedState(track.durationMs)
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            val player = viewModel.dacpPlayer
            if (player != null) {
                position = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                duration = if (d != C.TIME_UNSET && d > 0) d else trackDuration
                playing = player.playWhenReady
            }
            delay(500)
        }
    }
    val art = track.coverArt
    val cover = remember(art) { art?.asImageBitmap() }
    // colours and the soft background are worked out once per cover, off the main thread
    var colors by remember { mutableStateOf(CoverColors.Default) }
    var coverBlur by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(art) {
        if (art == null) {
            colors = CoverColors.Default
            coverBlur = null
            return@LaunchedEffect
        }
        val (c, b) = withContext(Dispatchers.Default) {
            runCatching { extractCoverColors(art) }.getOrDefault(CoverColors.Default) to
                runCatching { softBlur(art).asImageBitmap() }.getOrNull()
        }
        colors = c
        coverBlur = b
    }
    val vinyl by viewModel.pref(Prefs.NOW_PLAYING_VINYL).collectAsState()
    val styleName by viewModel.pref(Prefs.NOW_PLAYING_VINYL_STYLE).collectAsState()
    val style = remember(styleName) { VinylStyle.entries.firstOrNull { it.name == styleName } ?: VinylStyle.BLACK }
    var liquidSeed by remember { mutableIntStateOf(1 + Random.nextInt(400)) }
    TvosNowPlayingScreen(
        state = TvosNowPlayingState(
            title = track.title,
            artist = track.artist,
            album = track.album,
            cover = cover,
            coverBlur = coverBlur,
            positionMs = position,
            durationMs = duration,
            playing = playing,
            vinyl = vinyl,
            vinylStyle = style,
            colors = colors,
            vinylSeed = (track.album + "\u0000" + track.artist).hashCode(),
            liquidSeed = liquidSeed,
        ),
        onPrevious = { viewModel.dacpPlayer?.seekToPrevious() },
        onPlayPause = {
            viewModel.dacpPlayer?.let { p ->
                val wasPlaying = p.playWhenReady
                if (wasPlaying) p.pause() else p.play()
                playing = !wasPlaying
            }
        },
        onNext = { viewModel.dacpPlayer?.seekToNext() },
        onToggleVinyl = { viewModel.set(Prefs.NOW_PLAYING_VINYL, !vinyl) },
        onNextVinylStyle = {
            val next = VINYL_ORDER[(VINYL_ORDER.indexOf(style) + 1) % VINYL_ORDER.size]
            // every time Liquid comes round it pours a new pattern
            if (next == VinylStyle.LIQUID) liquidSeed = 1 + Random.nextInt(400)
            viewModel.set(Prefs.NOW_PLAYING_VINYL_STYLE, next.name)
        },
    )
}

/** Log viewer that scrolls with the remote's up/down keys. */
@Composable
private fun TvosLogs(viewModel: MainViewModel) {
    val logs by viewModel.logs.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var listFocused by remember { mutableStateOf(false) }
    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty() && !listFocused) listState.scrollToItem(logs.size - 1)
    }
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onFocusChanged { listFocused = it.isFocused }
                .border(
                    2.dp,
                    if (listFocused) Color.White else Color.White.copy(alpha = 0.06f),
                    RoundedCornerShape(16.dp)
                )
                .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .onPreviewKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (e.key) {
                        Key.DirectionDown -> {
                            // at the end of the log, down moves on to the Clear button
                            if (!listState.canScrollForward) false else {
                                scope.launch { listState.animateScrollBy(260f) }
                                true
                            }
                        }
                        Key.DirectionUp -> {
                            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                            if (atTop) false else {
                                scope.launch { listState.animateScrollBy(-260f) }
                                true
                            }
                        }
                        else -> false
                    }
                }
                .focusable()
        ) {
            items(logs) { line ->
                Text(line, style = TvosType.Mono, color = TvosColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))
        TvosButton(
            text = stringResource(R.string.btn_clear),
            icon = Icons.Rounded.DeleteSweep,
            onClick = viewModel::clearLogs
        )
    }
}

private fun localIpv4(): String? = runCatching {
    NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        .filter { it.isUp && !it.isLoopback && !it.isVirtual }
        .sortedBy { ni ->
            when {
                ni.name.startsWith("eth") -> 0
                ni.name.startsWith("wlan") -> 1
                else -> 2
            }
        }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress
}.getOrNull()
