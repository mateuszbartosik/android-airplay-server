package io.github.jqssun.airplay.ui.tvos

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Image
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.lerp
import kotlin.math.exp
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.ui.requestFocusUntilLanded

data class TvosNowPlayingState(
    val title: String,
    val artist: String,
    val album: String,
    val cover: ImageBitmap?,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    /** Show the artwork as a spinning record instead of a flat cover. */
    val vinyl: Boolean = false,
)

/** Full-screen "Now Playing", modelled on the tvOS Music player: blurred artwork behind, big cover on the left. */
@Composable
fun TvosNowPlayingScreen(
    state: TvosNowPlayingState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleVinyl: () -> Unit = {},
) {
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { playFocus.requestFocusUntilLanded(attempts = 20) }

    Box(modifier = Modifier.fillMaxSize().background(TvosColors.Background)) {
        Crossfade(targetState = state.cover, label = "npBackground") { cover ->
            if (cover != null) {
                Box(Modifier.fillMaxSize()) {
                    Image(
                        bitmap = cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.35f
                                scaleY = 1.35f
                            }
                            .blur(90.dp)
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.65f))
                                )
                            )
                    )
                }
            } else {
                TvosAmbientBackground()
            }
        }

        TvosClock(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 48.dp, vertical = 30.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 72.dp, end = 72.dp, top = 56.dp, bottom = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(56.dp)
        ) {
            Artwork(state.cover, vinyl = state.vinyl, spinning = state.vinyl && state.playing)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.tvos_now_playing).uppercase(),
                    style = TvosType.Caption,
                    color = TvosColors.TextTertiary
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.title.ifEmpty { stringResource(R.string.unknown_track) },
                    style = TvosType.Title1,
                    color = TvosColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.artist.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.artist,
                        style = TvosType.Title3,
                        color = TvosColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.album.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.album,
                        style = TvosType.Body,
                        color = TvosColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(34.dp))
                ProgressBar(state.positionMs, state.durationMs)
                Spacer(Modifier.height(30.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    TvosCircleButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.tvos_cd_previous),
                        onClick = onPrevious,
                        size = 60.dp,
                        iconSize = 30.dp
                    )
                    TvosCircleButton(
                        icon = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        onClick = onPlayPause,
                        size = 76.dp,
                        iconSize = 40.dp,
                        focusRequester = playFocus
                    )
                    TvosCircleButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = stringResource(R.string.tvos_cd_next),
                        onClick = onNext,
                        size = 60.dp,
                        iconSize = 30.dp
                    )
                    Spacer(Modifier.width(18.dp))
                    TvosCircleButton(
                        icon = if (state.vinyl) Icons.Rounded.Image else Icons.Rounded.Album,
                        contentDescription = stringResource(
                            if (state.vinyl) R.string.tvos_cd_show_cover else R.string.tvos_cd_show_vinyl
                        ),
                        onClick = onToggleVinyl,
                        size = 52.dp,
                        iconSize = 26.dp
                    )
                }
            }
        }
    }
}

// Label covers about a third of a 12" record, like a real center label.
private const val LABEL_FRACTION = 0.35f
// 33 1/3 rpm in degrees per second
private const val SPIN_DEG_PER_SEC = 200f

/**
 * Album art that can morph into a vinyl record: the cover shrinks into the center label
 * while a black disc grows behind it. The record turns only while music is playing and
 * spins up and winds down smoothly. The light on the vinyl stays put, like on a real deck.
 */
@Composable
private fun Artwork(cover: ImageBitmap?, vinyl: Boolean, spinning: Boolean) {
    val t by animateFloatAsState(
        targetValue = if (vinyl) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "vinylMorph"
    )
    val angle = rememberSpinAngle(spinning)
    BoxWithConstraints(modifier = Modifier.fillMaxHeight(0.78f)) {
        val side = maxHeight
        Box(modifier = Modifier.size(side), contentAlignment = Alignment.Center) {
            if (t > 0.001f) {
                val discScale = 0.55f + 0.45f * t
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = discScale
                            scaleY = discScale
                            alpha = t
                            rotationZ = angle.value * t
                            shadowElevation = 30.dp.toPx() * t
                            shape = CircleShape
                            clip = false
                        }
                ) {
                    VinylDisc(Modifier.fillMaxSize())
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = discScale
                            scaleY = discScale
                            alpha = t
                        }
                ) { drawVinylSheen() }
            }

            val labelSize = lerp(side, side * LABEL_FRACTION, t)
            val corner = (5f + 45f * t).roundToInt()
            Box(
                modifier = Modifier
                    .size(labelSize)
                    .graphicsLayer {
                        rotationZ = angle.value * t
                        shadowElevation = 36.dp.toPx() * (1f - t)
                        shape = RoundedCornerShape(percent = corner)
                        clip = true
                    }
                    .background(
                        if (cover == null) lerp(TvosColors.PanelRaised, Color(0xFFB0302A), t) else Color.Black
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover,
                        contentDescription = stringResource(R.string.cd_cover_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = TvosColors.TextTertiary.copy(alpha = 0.4f * (1f - t)),
                        modifier = Modifier.size(labelSize * 0.3f)
                    )
                }
            }

            // spindle hole
            if (t > 0.4f) {
                Box(
                    modifier = Modifier
                        .size(side * 0.028f)
                        .graphicsLayer { alpha = ((t - 0.4f) / 0.6f).coerceIn(0f, 1f) }
                        .clip(CircleShape)
                        .background(Color(0xFF09090B))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                )
            }
        }
    }
}

/** Rotation that eases towards 33 1/3 rpm while [spinning] and back to rest when it stops. */
@Composable
private fun rememberSpinAngle(spinning: Boolean): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    val speed = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        val target = if (spinning) SPIN_DEG_PER_SEC else 0f
        var last = 0L
        while (spinning || speed.floatValue > 0.5f) {
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    // spin up in about a second, wind down a little slower
                    val k = if (spinning) 3f else 1.8f
                    speed.floatValue += (target - speed.floatValue) * (1f - exp(-k * dt))
                    angle.floatValue = (angle.floatValue + speed.floatValue * dt) % 360f
                }
                last = now
            }
        }
        speed.floatValue = 0f
    }
    return angle
}

/** Black disc with fine grooves, track gaps and a rim. Drawn once; rotation happens in the layer. */
@Composable
private fun VinylDisc(modifier: Modifier) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f
        val c = center
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF1B1B1F), Color(0xFF0C0C0E), Color(0xFF060607)),
                center = c,
                radius = r
            ),
            radius = r,
            center = c
        )
        val hair = Stroke(width = 1f)
        val grooveStart = r * (LABEL_FRACTION + 0.07f)
        val grooveEnd = r * 0.965f
        val step = 1.6f
        var rr = grooveStart
        var i = 0
        while (rr < grooveEnd) {
            val a = 0.018f + 0.03f * (((i * 37) % 11) / 10f)
            drawCircle(color = Color.White.copy(alpha = a), radius = rr, center = c, style = hair)
            rr += step
            i++
        }
        // gaps between tracks
        listOf(0.52f, 0.63f, 0.74f, 0.86f).forEach { f ->
            drawCircle(color = Color.Black.copy(alpha = 0.55f), radius = r * f, center = c, style = Stroke(width = r * 0.009f))
            drawCircle(color = Color.White.copy(alpha = 0.05f), radius = r * f + r * 0.008f, center = c, style = hair)
        }
        // smooth run-out area around the label
        drawCircle(color = Color.White.copy(alpha = 0.06f), radius = r * (LABEL_FRACTION + 0.065f), center = c, style = hair)
        // rim
        drawCircle(color = Color.White.copy(alpha = 0.10f), radius = r - 1.5f, center = c, style = Stroke(width = 1.5f))
    }
}

/** Two soft reflections on opposite sides; they do not rotate with the record. */
private fun DrawScope.drawVinylSheen() {
    val r = size.minDimension / 2f
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to Color.Transparent,
            0.06f to Color.White.copy(alpha = 0.10f),
            0.14f to Color.Transparent,
            0.50f to Color.Transparent,
            0.56f to Color.White.copy(alpha = 0.07f),
            0.64f to Color.Transparent,
            1.00f to Color.Transparent,
            center = center
        ),
        radius = r,
        center = center
    )
}

@Composable
private fun ProgressBar(positionMs: Long, durationMs: Long) {
    val known = durationMs > 0
    val fraction = if (known) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f))
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(formatTime(positionMs), style = TvosType.Callout, color = TvosColors.TextSecondary)
            Spacer(Modifier.weight(1f))
            Text(
                if (known) "-" + formatTime((durationMs - positionMs).coerceAtLeast(0)) else "",
                style = TvosType.Callout,
                color = TvosColors.TextSecondary
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
