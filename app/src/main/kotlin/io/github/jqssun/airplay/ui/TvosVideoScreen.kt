package io.github.jqssun.airplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Airplay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.service.AirPlayService
import io.github.jqssun.airplay.ui.gestures.VideoContentScale
import io.github.jqssun.airplay.ui.tvos.TvosButton
import io.github.jqssun.airplay.ui.tvos.TvosColors
import io.github.jqssun.airplay.ui.tvos.TvosTextShadow
import io.github.jqssun.airplay.ui.tvos.TvosType
import io.github.jqssun.airplay.ui.tvos.formatTime
import io.github.jqssun.airplay.ui.tvos.glass
import io.github.jqssun.airplay.viewmodel.MainViewModel
import java.text.NumberFormat
import kotlinx.coroutines.delay

private val TV_SPEEDS = listOf(1f, 1.25f, 1.5f, 2f, 0.75f)
private val TV_FITS = listOf(VideoContentScale.BEST_FIT, VideoContentScale.CROP, VideoContentScale.STRETCH)
private const val OVERLAY_HIDE_MS = 4_000L

/**
 * AirPlay video (the AirPlay icon in an app, not mirroring) in the style of the Apple TV player:
 * the picture edge to edge, and on any key a bottom panel with title, source and a scrubber.
 * OK pauses, left and right jump 10 seconds, down reaches speed and picture size.
 */
@Composable
fun TvosVideoScreen(viewModel: MainViewModel, active: Boolean) {
    val aspect by viewModel.videoPlaybackAspect.collectAsState()
    val videoSize by viewModel.videoPlaybackSize.collectAsState()
    val playing by viewModel.videoPlaying.collectAsState()
    val positionMs by viewModel.videoPositionMs.collectAsState()
    val durationMs by viewModel.videoDurationMs.collectAsState()
    val scrubMs by viewModel.videoScrubPositionMs.collectAsState()
    val buffering by viewModel.videoBuffering.collectAsState()
    val title by viewModel.videoTitle.collectAsState()
    val speed by viewModel.videoSpeed.collectAsState()
    val sender by viewModel.senderName.collectAsState()

    var fit by remember { mutableStateOf(VideoContentScale.BEST_FIT) }
    var overlay by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    var buttonsFocused by remember { mutableStateOf(false) }
    val rootFocus = remember { FocusRequester() }
    val speedFocus = remember { FocusRequester() }

    fun show() {
        overlay = true
        poke++
    }

    LaunchedEffect(Unit) { rootFocus.requestFocusUntilLanded(attempts = 20) }
    // the panel steps aside while the video plays; it stays while paused, loading or in use
    LaunchedEffect(poke, playing, active, buttonsFocused) {
        if (!active || !playing || buttonsFocused) return@LaunchedEffect
        delay(OVERLAY_HIDE_MS)
        overlay = false
    }

    BackHandler {
        when {
            buttonsFocused -> runCatching { rootFocus.requestFocus() }
            overlay && active -> overlay = false
            else -> viewModel.stopVideoPlayback()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onFocusChanged { if (it.isFocused) buttonsFocused = false }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (buttonsFocused) {
                    poke++
                    if (e.key == Key.DirectionUp) {
                        runCatching { rootFocus.requestFocus() }
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                val step = AirPlayService.VIDEO_SEEK_STEP_MS
                when (e.key) {
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.Spacebar -> {
                        viewModel.toggleVideoPlayPause()
                        show()
                        true
                    }
                    Key.MediaPlay -> { viewModel.setVideoPlaying(true); show(); true }
                    Key.MediaPause -> { viewModel.setVideoPlaying(false); show(); true }
                    Key.DirectionLeft, Key.MediaRewind -> { viewModel.seekVideoBy(-step); show(); true }
                    Key.DirectionRight, Key.MediaFastForward -> { viewModel.seekVideoBy(step); show(); true }
                    Key.MediaStop -> { viewModel.stopVideoPlayback(); true }
                    Key.DirectionUp -> { show(); true }
                    Key.DirectionDown -> {
                        show()
                        runCatching { speedFocus.requestFocus() }
                        true
                    }
                    else -> false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        VideoContentFrame(aspect = aspect, videoSizePx = videoSize, contentScale = fit, zoom = 1f) { sizeModifier ->
            VideoSurfaceView(
                onSurfaceAvailable = { viewModel.onVideoPlaybackSurfaceAvailable(it) },
                onSurfaceDestroyed = { viewModel.onVideoPlaybackSurfaceDestroyed(it) },
                applyAspectRatio = false,
                modifier = sizeModifier
            )
        }

        AnimatedVisibility(visible = overlay, enter = fadeIn(tween(250)), exit = fadeOut(tween(350))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.68f to Color.Black.copy(alpha = 0.35f),
                            1f to Color.Black.copy(alpha = 0.78f),
                        )
                    )
            )
        }

        if (buffering || !active) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.2f),
                strokeWidth = 3.dp
            )
        } else {
            AnimatedVisibility(visible = overlay && !playing, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .offset(y = (-34).dp)
                        .size(84.dp)
                        .glass(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(42.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = overlay,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(350)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 72.dp, end = 72.dp, bottom = 42.dp)
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Airplay,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = if (sender.isNotEmpty()) stringResource(R.string.tvos_video_from, sender)
                                else stringResource(R.string.tvos_video_airplay),
                                style = TvosType.Callout.copy(fontSize = 13.5.sp, shadow = TvosTextShadow),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title.ifEmpty { stringResource(R.string.tvos_video_untitled) },
                            style = TvosType.Title1.copy(fontSize = 30.sp, lineHeight = 36.sp, shadow = TvosTextShadow),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvosButton(
                            text = formatSpeed(speed),
                            icon = Icons.Rounded.Speed,
                            compact = true,
                            focusRequester = speedFocus,
                            onClick = {
                                val i = TV_SPEEDS.indexOfFirst { kotlin.math.abs(it - speed) < 0.01f }
                                viewModel.setVideoSpeed(TV_SPEEDS[(i + 1).mod(TV_SPEEDS.size)])
                                poke++
                            },
                            modifier = Modifier.onFocusChanged { if (it.hasFocus) buttonsFocused = true }
                        )
                        TvosButton(
                            text = stringResource(fitLabel(fit)),
                            icon = Icons.Rounded.AspectRatio,
                            compact = true,
                            onClick = {
                                val i = TV_FITS.indexOf(fit)
                                fit = TV_FITS[(i + 1).mod(TV_FITS.size)]
                                poke++
                            },
                            modifier = Modifier.onFocusChanged { if (it.hasFocus) buttonsFocused = true }
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Scrubber(
                    positionMs = scrubMs ?: positionMs,
                    durationMs = durationMs,
                    // the scrubber is "focused" whenever the panel is up and the buttons are not
                    active = !buttonsFocused
                )
            }
        }
    }
}

@Composable
private fun Scrubber(positionMs: Long, durationMs: Long, active: Boolean) {
    val known = durationMs > 0
    val fraction = if (known) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val track by animateDpAsState(if (active) 7.dp else 4.5.dp, tween(200), label = "scrubTrack")
    val knob by animateDpAsState(if (active) 20.dp else 15.dp, tween(200), label = "scrubKnob")
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val width = maxWidth
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(track)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(Color.White))
            }
            if (known) {
                Box(
                    Modifier
                        .offset(x = width * fraction - knob / 2)
                        .size(knob)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                formatTime(positionMs),
                style = TvosType.Callout.copy(fontWeight = FontWeight.Medium, shadow = TvosTextShadow),
                color = TvosColors.TextPrimary.copy(alpha = 0.78f)
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (known) "-" + formatTime((durationMs - positionMs).coerceAtLeast(0)) else "",
                style = TvosType.Callout.copy(fontWeight = FontWeight.Medium, shadow = TvosTextShadow),
                color = TvosColors.TextPrimary.copy(alpha = 0.78f)
            )
        }
    }
}

private fun formatSpeed(speed: Float): String {
    val nf = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }
    return nf.format(speed.toDouble()) + "×"
}

private fun fitLabel(fit: VideoContentScale): Int = when (fit) {
    VideoContentScale.CROP -> R.string.tvos_video_fill
    VideoContentScale.STRETCH -> R.string.tvos_video_stretch
    else -> R.string.tvos_video_fit
}
