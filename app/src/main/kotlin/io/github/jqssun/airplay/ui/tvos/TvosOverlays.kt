package io.github.jqssun.airplay.ui.tvos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.ui.requestFocusUntilLanded

/** AirPlay pairing code, shown big enough to read from the sofa. */
@Composable
fun TvosPinOverlay(pin: String, onDismiss: () -> Unit) {
    val okFocus = remember { FocusRequester() }

    // a Dialog window keeps D-pad focus inside the card
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(pin) { okFocus.requestFocusUntilLanded(attempts = 20) }
        Column(
            modifier = Modifier
                .widthIn(min = 440.dp)
                .shadow(40.dp, RoundedCornerShape(32.dp), clip = false)
                .clip(RoundedCornerShape(32.dp))
                .background(TvosColors.Panel)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(32.dp))
                .padding(horizontal = 56.dp, vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(56.dp).glass(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                stringResource(R.string.tvos_pin_title),
                style = TvosType.Title2,
                color = TvosColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.tvos_pin_subtitle),
                style = TvosType.Body,
                color = TvosColors.TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                pin.forEach { digit ->
                    Box(
                        modifier = Modifier
                            .size(width = 68.dp, height = 84.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(TvosColors.PanelRaised)
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$digit", style = TvosType.Display.copy(fontSize = TvosType.Title1.fontSize), color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(34.dp))
            TvosButton(
                text = stringResource(R.string.btn_ok),
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = 180.dp),
                focusRequester = okFocus
            )
        }
    }
}

/**
 * Two-pane layout used by tvOS Settings: a large symbol and title on the left,
 * the actual list on a dark panel on the right.
 */
@Composable
fun TvosPanelScreen(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    BackHandler(onBack = onBack)
    // land on the first row of the list, so the remote works right away
    val contentFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { contentFocus.requestFocusUntilLanded(attempts = 20) }
    Box(modifier = Modifier.fillMaxSize()) {
        TvosAmbientBackground()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 48.dp, end = 40.dp, top = 32.dp, bottom = 32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(0.38f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(150.dp).glass(CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(72.dp))
                }
                Spacer(Modifier.height(24.dp))
                Text(title, style = TvosType.Title1, color = TvosColors.TextPrimary, textAlign = TextAlign.Center)
                if (subtitle != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, style = TvosType.Body, color = TvosColors.TextSecondary, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.width(32.dp))
            Box(
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(TvosColors.Panel.copy(alpha = 0.92f))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(28.dp))
                    .focusRequester(contentFocus)
            ) {
                content()
            }
        }
    }
}
