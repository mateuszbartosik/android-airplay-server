package io.github.jqssun.airplay.ui.tvos

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Airplay
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.ui.requestFocusUntilLanded

enum class TvosReceiverStatus { STOPPED, READY, CONNECTING, MIRRORING, PLAYING_AUDIO, NEEDS_PERMISSION, ERROR }

data class TvosHomeState(
    val serverName: String,
    val status: TvosReceiverStatus,
    val address: String?,
    /** Local-network permission can be granted in-app (ASK) or only from system settings. */
    val permissionNeedsSettings: Boolean = false,
)

@Composable
fun TvosHomeScreen(
    state: TvosHomeState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onGrant: () -> Unit,
    onShowScreen: () -> Unit,
    onShowNowPlaying: () -> Unit,
    onSettings: () -> Unit,
    onDiagnostics: () -> Unit,
) {
    val status = state.status
    val stoppedLook = status == TvosReceiverStatus.STOPPED || status == TvosReceiverStatus.ERROR
    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(status) { primaryFocus.requestFocusUntilLanded(attempts = 20) }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(targetState = stoppedLook, label = "ambientPalette") { stopped ->
            TvosAmbientBackground(palette = if (stopped) StoppedAmbientPalette else DefaultAmbientPalette)
        }

        // top bar: status on the left, clock on the right (tvOS keeps the time top-right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 30.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvosStatusPill(text = statusLabel(status), dot = statusColor(status))
            if (state.address != null && status != TvosReceiverStatus.STOPPED) {
                Spacer(Modifier.width(14.dp))
                Text(state.address, style = TvosType.Callout, color = TvosColors.TextTertiary)
            }
            Spacer(Modifier.weight(1f))
            TvosClock()
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-22).dp)
                .oledDrift(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BeaconGlyph(status)
            Spacer(Modifier.height(30.dp))
            Text(
                text = state.serverName,
                style = TvosType.Display,
                color = TvosColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 760.dp)
            )
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "subtitle"
            ) { s ->
                Text(
                    text = subtitle(s),
                    style = TvosType.Body,
                    color = TvosColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 620.dp)
                )
            }
            if (status == TvosReceiverStatus.READY) {
                Spacer(Modifier.height(30.dp))
                StepsRow(state.serverName)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (status) {
                TvosReceiverStatus.NEEDS_PERMISSION -> TvosButton(
                    text = stringResource(if (state.permissionNeedsSettings) R.string.tvos_btn_open_settings else R.string.tvos_btn_allow),
                    icon = Icons.Rounded.LockOpen,
                    onClick = onGrant,
                    focusRequester = primaryFocus
                )
                TvosReceiverStatus.STOPPED, TvosReceiverStatus.ERROR -> TvosButton(
                    text = stringResource(R.string.tvos_btn_turn_on),
                    icon = Icons.Rounded.PowerSettingsNew,
                    onClick = onStart,
                    focusRequester = primaryFocus
                )
                TvosReceiverStatus.MIRRORING -> TvosButton(
                    text = stringResource(R.string.tvos_btn_show_screen),
                    icon = Icons.Rounded.Tv,
                    onClick = onShowScreen,
                    focusRequester = primaryFocus
                )
                TvosReceiverStatus.PLAYING_AUDIO -> TvosButton(
                    text = stringResource(R.string.tvos_btn_now_playing),
                    icon = Icons.Rounded.MusicNote,
                    onClick = onShowNowPlaying,
                    focusRequester = primaryFocus
                )
                TvosReceiverStatus.READY, TvosReceiverStatus.CONNECTING -> TvosButton(
                    text = stringResource(R.string.tvos_btn_settings),
                    icon = Icons.Rounded.Settings,
                    onClick = onSettings,
                    focusRequester = primaryFocus
                )
            }
            if (status != TvosReceiverStatus.READY && status != TvosReceiverStatus.CONNECTING) {
                TvosButton(
                    text = stringResource(R.string.tvos_btn_settings),
                    icon = Icons.Rounded.Settings,
                    onClick = onSettings
                )
            }
            TvosButton(
                text = stringResource(R.string.tvos_btn_diagnostics),
                icon = Icons.Rounded.Info,
                onClick = onDiagnostics
            )
            if (status == TvosReceiverStatus.READY || status == TvosReceiverStatus.CONNECTING ||
                status == TvosReceiverStatus.MIRRORING || status == TvosReceiverStatus.PLAYING_AUDIO
            ) {
                TvosButton(
                    text = stringResource(R.string.tvos_btn_turn_off),
                    icon = Icons.Rounded.PowerSettingsNew,
                    onClick = onStop
                )
            }
        }
    }
}

@Composable
private fun statusLabel(s: TvosReceiverStatus): String = stringResource(
    when (s) {
        TvosReceiverStatus.STOPPED -> R.string.tvos_status_off
        TvosReceiverStatus.READY -> R.string.tvos_status_ready
        TvosReceiverStatus.CONNECTING -> R.string.tvos_status_connecting
        TvosReceiverStatus.MIRRORING -> R.string.tvos_status_mirroring
        TvosReceiverStatus.PLAYING_AUDIO -> R.string.tvos_status_playing
        TvosReceiverStatus.NEEDS_PERMISSION -> R.string.tvos_status_permission
        TvosReceiverStatus.ERROR -> R.string.tvos_status_error
    }
)

private fun statusColor(s: TvosReceiverStatus): Color = when (s) {
    TvosReceiverStatus.READY, TvosReceiverStatus.MIRRORING, TvosReceiverStatus.PLAYING_AUDIO -> TvosColors.Green
    TvosReceiverStatus.CONNECTING, TvosReceiverStatus.NEEDS_PERMISSION -> TvosColors.Orange
    TvosReceiverStatus.ERROR -> TvosColors.Red
    TvosReceiverStatus.STOPPED -> TvosColors.TextTertiary
}

@Composable
private fun subtitle(s: TvosReceiverStatus): String = stringResource(
    when (s) {
        TvosReceiverStatus.STOPPED -> R.string.tvos_sub_off
        TvosReceiverStatus.READY -> R.string.tvos_sub_ready
        TvosReceiverStatus.CONNECTING -> R.string.tvos_sub_connecting
        TvosReceiverStatus.MIRRORING -> R.string.tvos_sub_mirroring
        TvosReceiverStatus.PLAYING_AUDIO -> R.string.tvos_sub_playing
        TvosReceiverStatus.NEEDS_PERMISSION -> R.string.tvos_sub_permission
        TvosReceiverStatus.ERROR -> R.string.tvos_sub_error
    }
)

/** Glass disc with the AirPlay glyph; broadcasts soft rings while waiting for a sender. */
@Composable
private fun BeaconGlyph(status: TvosReceiverStatus) {
    val broadcasting = status == TvosReceiverStatus.READY
    val transition = rememberInfiniteTransition(label = "beacon")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 3_600, easing = LinearEasing), RepeatMode.Restart),
        label = "beaconPhase"
    )
    Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
        if (broadcasting) {
            Canvas(modifier = Modifier.size(128.dp)) {
                val base = size.minDimension / 2f
                for (i in 0 until 3) {
                    val p = (t + i / 3f) % 1f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f * (1f - p)),
                        radius = base * (1f + p * 0.9f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(112.dp)
                .glass(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            when (status) {
                TvosReceiverStatus.CONNECTING -> CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.15f),
                    strokeWidth = 3.dp
                )
                else -> Icon(
                    imageVector = glyphFor(status),
                    contentDescription = null,
                    tint = if (status == TvosReceiverStatus.STOPPED) TvosColors.TextTertiary else Color.White,
                    modifier = Modifier.size(52.dp)
                )
            }
        }
    }
}

private fun glyphFor(s: TvosReceiverStatus): ImageVector = when (s) {
    TvosReceiverStatus.MIRRORING -> Icons.Rounded.CastConnected
    TvosReceiverStatus.PLAYING_AUDIO -> Icons.Rounded.MusicNote
    TvosReceiverStatus.ERROR -> Icons.Rounded.ErrorOutline
    TvosReceiverStatus.NEEDS_PERMISSION -> Icons.Rounded.LockOpen
    TvosReceiverStatus.STOPPED -> Icons.Rounded.Cast
    else -> Icons.Rounded.Airplay
}

/** "Open Control Center > Screen Mirroring > pick this TV" as three glass capsules. */
@Composable
private fun StepsRow(serverName: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Step(1, stringResource(R.string.tvos_step_control_center))
        StepArrow()
        Step(2, stringResource(R.string.tvos_step_screen_mirroring))
        StepArrow()
        Step(3, stringResource(R.string.tvos_step_choose, serverName))
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(
        modifier = Modifier
            .glass(RoundedCornerShape(16.dp))
            .padding(start = 8.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .glass(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = TvosType.Callout, color = TvosColors.TextPrimary)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = TvosType.Callout,
            color = TvosColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 230.dp)
        )
    }
}

@Composable
private fun StepArrow() {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = TvosColors.TextTertiary,
        modifier = Modifier.padding(horizontal = 6.dp).size(22.dp)
    )
}
