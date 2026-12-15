package io.github.jqssun.airplay.ui.tvos

import androidx.compose.animation.Crossfade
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
)

/** Full-screen "Now Playing", modelled on the tvOS Music player: blurred artwork behind, big cover on the left. */
@Composable
fun TvosNowPlayingScreen(
    state: TvosNowPlayingState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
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
                .padding(start = 72.dp, end = 72.dp, top = 56.dp, bottom = 48.dp)
                .oledDrift(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(56.dp)
        ) {
            Artwork(state.cover)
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
                }
            }
        }
    }
}

@Composable
private fun Artwork(cover: ImageBitmap?) {
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(modifier = Modifier.fillMaxHeight(0.78f)) {
        val side = maxHeight
        Box(
            modifier = Modifier
                .size(side)
                .shadow(36.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .then(if (cover == null) Modifier.glass(shape) else Modifier),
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
                    tint = TvosColors.TextTertiary,
                    modifier = Modifier.size(side * 0.3f)
                )
            }
        }
    }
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
