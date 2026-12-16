package io.github.jqssun.airplay.ui.tvos

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import io.github.jqssun.airplay.ui.requestFocusUntilLanded
import io.github.jqssun.airplay.update.UpdateState

enum class TvosReceiverStatus { STOPPED, READY, CONNECTING, MIRRORING, PLAYING_AUDIO, NEEDS_PERMISSION, ERROR }

data class TvosHomeState(
    val serverName: String,
    val status: TvosReceiverStatus,
    /** Local-network permission can be granted in-app (ASK) or only from system settings. */
    val permissionNeedsSettings: Boolean = false,
    val update: UpdateState = UpdateState.Idle,
)

/**
 * Home screen kept as plain as Apple TV's: a photo, the receiver's name and what it is doing.
 * Settings and power sit small in the top-right corner. Nothing is highlighted until the
 * remote is touched, so the screen reads as a picture, not a menu.
 */
@Composable
fun TvosHomeScreen(
    state: TvosHomeState,
    backdrop: PhotoBackdropState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onGrant: () -> Unit,
    onShowScreen: () -> Unit,
    onShowNowPlaying: () -> Unit,
    onSettings: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    val status = state.status
    val action = homeAction(status, state.permissionNeedsSettings, onStart, onGrant, onShowScreen, onShowNowPlaying)

    val rootFocus = remember { FocusRequester() }
    val actionFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    var rootFocused by remember { mutableStateOf(false) }
    var actionFocused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { rootFocus.requestFocusUntilLanded(attempts = 20) }
    // the action button can vanish under the focus when the status changes; fall back to the quiet state
    LaunchedEffect(action == null) {
        if (action == null && actionFocused) rootFocus.requestFocusUntilLanded(attempts = 10)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(rootFocus)
            .onFocusChanged { rootFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { e ->
                if (!rootFocused || e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        // first touch of the remote only wakes the highlight
                        runCatching { (if (action != null) actionFocus else settingsFocus).requestFocus() }
                        true
                    }
                    else -> false
                }
            }
    ) {
        TvosPhotoBackdrop(backdrop)

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 30.dp, end = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UpdateHint(state.update, onInstallUpdate)
            TvosClock(modifier = Modifier.padding(end = 8.dp), shadow = true)
            TvosCircleButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.tvos_btn_settings),
                onClick = onSettings,
                size = 40.dp,
                iconSize = 21.dp,
                focusRequester = settingsFocus
            )
            val off = status == TvosReceiverStatus.STOPPED || status == TvosReceiverStatus.ERROR
            TvosCircleButton(
                icon = Icons.Rounded.PowerSettingsNew,
                contentDescription = stringResource(if (off) R.string.tvos_cd_power_on else R.string.tvos_cd_power_off),
                onClick = if (off) onStart else onStop,
                size = 40.dp,
                iconSize = 21.dp
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 48.dp, bottom = 42.dp)
                .widthIn(max = 600.dp)
        ) {
            Text(
                text = state.serverName,
                style = TvosType.Display.copy(shadow = TvosTextShadow),
                color = TvosColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                label = "homeStatus"
            ) { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (s == TvosReceiverStatus.CONNECTING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(s)))
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = statusText(s, state.permissionNeedsSettings),
                        style = TvosType.Title3.copy(fontSize = 17.sp, lineHeight = 24.sp, shadow = TvosTextShadow),
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 2
                    )
                }
            }
            AnimatedVisibility(visible = action != null, enter = fadeIn(), exit = fadeOut()) {
                // keep the last label while fading out
                var shown by remember { mutableStateOf(action) }
                if (action != null) shown = action
                shown?.let { a ->
                    TvosButton(
                        text = a.label,
                        onClick = a.onClick,
                        focusRequester = actionFocus,
                        modifier = Modifier
                            .padding(top = 18.dp)
                            .onFocusChanged { actionFocused = it.hasFocus }
                    )
                }
            }
        }

        backdrop.author?.let { author ->
            Text(
                text = stringResource(R.string.tvos_photo_credit, author),
                style = TvosType.Callout.copy(fontSize = 11.sp, lineHeight = 14.sp, shadow = TvosTextShadow),
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 48.dp, bottom = 45.dp)
            )
        }
    }
}

private class HomeAction(val label: String, val onClick: () -> Unit)

@Composable
private fun homeAction(
    s: TvosReceiverStatus,
    needsSettings: Boolean,
    onStart: () -> Unit,
    onGrant: () -> Unit,
    onShowScreen: () -> Unit,
    onShowNowPlaying: () -> Unit,
): HomeAction? = when (s) {
    TvosReceiverStatus.STOPPED -> HomeAction(stringResource(R.string.tvos_btn_turn_on), onStart)
    TvosReceiverStatus.ERROR -> HomeAction(stringResource(R.string.tvos_btn_retry), onStart)
    TvosReceiverStatus.NEEDS_PERMISSION -> HomeAction(
        stringResource(if (needsSettings) R.string.tvos_btn_open_settings else R.string.tvos_btn_allow), onGrant
    )
    TvosReceiverStatus.MIRRORING -> HomeAction(stringResource(R.string.tvos_btn_show_screen), onShowScreen)
    TvosReceiverStatus.PLAYING_AUDIO -> HomeAction(stringResource(R.string.tvos_btn_now_playing), onShowNowPlaying)
    TvosReceiverStatus.READY, TvosReceiverStatus.CONNECTING -> null
}

@Composable
private fun statusText(s: TvosReceiverStatus, needsSettings: Boolean): String = stringResource(
    when (s) {
        TvosReceiverStatus.STOPPED -> R.string.tvos_home_off
        TvosReceiverStatus.READY -> R.string.tvos_home_ready
        TvosReceiverStatus.CONNECTING -> R.string.tvos_home_connecting
        TvosReceiverStatus.MIRRORING -> R.string.tvos_home_mirroring
        TvosReceiverStatus.PLAYING_AUDIO -> R.string.tvos_home_playing
        TvosReceiverStatus.NEEDS_PERMISSION -> R.string.tvos_home_permission
        TvosReceiverStatus.ERROR -> R.string.tvos_home_error
    }
)

private fun statusColor(s: TvosReceiverStatus): Color = when (s) {
    TvosReceiverStatus.READY, TvosReceiverStatus.MIRRORING, TvosReceiverStatus.PLAYING_AUDIO -> TvosColors.Green
    TvosReceiverStatus.NEEDS_PERMISSION -> TvosColors.Orange
    TvosReceiverStatus.ERROR -> TvosColors.Red
    TvosReceiverStatus.STOPPED, TvosReceiverStatus.CONNECTING -> Color.White.copy(alpha = 0.45f)
}

/** A small pill next to the clock while a newer build is waiting on GitHub. */
@Composable
private fun UpdateHint(update: UpdateState, onInstall: () -> Unit) {
    when (update) {
        is UpdateState.Available -> TvosButton(
            text = stringResource(R.string.tvos_update_pill),
            icon = Icons.Rounded.Download,
            onClick = onInstall,
            compact = true
        )
        is UpdateState.Downloading -> TvosStatusPill(
            text = stringResource(R.string.tvos_update_downloading, (update.progress * 100).toInt()),
            dot = TvosColors.Blue
        )
        is UpdateState.Installing -> TvosStatusPill(
            text = stringResource(R.string.tvos_update_installing),
            dot = TvosColors.Blue
        )
        else -> Unit
    }
}
