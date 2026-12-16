package io.github.jqssun.airplay.ui.tvos

import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jqssun.airplay.R
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay

// Design tokens for the TV ("tvOS-like") interface.
// Canvas on a 1080p/4K Google TV is 960 x 540 dp, so values are roughly half of tvOS points.

object TvosColors {
    val Background = Color(0xFF050508)
    val TextPrimary = Color.White
    val TextSecondary = Color.White.copy(alpha = 0.64f)
    val TextTertiary = Color.White.copy(alpha = 0.40f)
    val GlassTop = Color.White.copy(alpha = 0.16f)
    val GlassBottom = Color.White.copy(alpha = 0.07f)
    val StrokeTop = Color.White.copy(alpha = 0.32f)
    val StrokeBottom = Color.White.copy(alpha = 0.06f)
    val Focused = Color.White
    val OnFocused = Color(0xFF0E0E12)
    val Green = Color(0xFF30D158)
    val Orange = Color(0xFFFF9F0A)
    val Red = Color(0xFFFF453A)
    val Blue = Color(0xFF0A84FF)
    val Panel = Color(0xFF16161B)
    val PanelRaised = Color(0xFF222229)
}

val TvosFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

val TvosDisplayFont = FontFamily(
    Font(R.font.inter_display_bold, FontWeight.Bold),
)

/** Soft drop shadow for text that sits on photos. */
val TvosTextShadow = Shadow(color = Color.Black.copy(alpha = 0.38f), offset = Offset(0f, 2f), blurRadius = 14f)

object TvosType {
    val Display = TextStyle(fontFamily = TvosDisplayFont, fontWeight = FontWeight.Bold, fontSize = 54.sp, lineHeight = 60.sp, letterSpacing = (-1.2).sp)
    val Title1 = TextStyle(fontFamily = TvosDisplayFont, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.6).sp)
    val Title2 = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp)
    val Title3 = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp)
    val Headline = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp)
    val Body = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp)
    val Callout = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
    val Caption = TextStyle(fontFamily = TvosFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.4.sp)
    val Mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp)
}

/** Translucent "glass" surface: soft vertical fill plus a hairline that is brighter at the top edge. */
fun Modifier.glass(shape: Shape): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(TvosColors.GlassTop, TvosColors.GlassBottom)), shape)
    .border(1.dp, Brush.verticalGradient(listOf(TvosColors.StrokeTop, TvosColors.StrokeBottom)), shape)

/**
 * Focus behaviour shared by every TV control: lift (scale + shadow) and turn solid white,
 * like tvOS buttons. Returns the modifier and whether the element is focused.
 */
@Composable
private fun rememberTvosFocus(): Pair<MutableInteractionSource, Boolean> {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    return source to focused
}

@Composable
fun TvosSurface(
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusedScale: Float = 1.08f,
    role: Role = Role.Button,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val (source, focused) = rememberTvosFocus()
    // one progress value drives fill, text colour and lift together, so focus in and out
    // look like the same move played forwards and backwards
    val progress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "tvosFocus"
    )
    val contentColor = lerp(TvosColors.TextPrimary, TvosColors.OnFocused, progress)
    // the shadow only makes sense under the opaque white fill; dropping it at once avoids
    // a dark smudge showing through the translucent glass while focus leaves
    val elevation = if (focused) 22.dp * progress else 0.dp
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = 1f + (focusedScale - 1f) * progress
                scaleX = s
                scaleY = s
            }
            .shadow(elevation, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
            .glass(shape)
            .background(TvosColors.Focused.copy(alpha = progress.coerceIn(0f, 1f)), shape)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(interactionSource = source, indication = null, role = role, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content(focused)
        }
    }
}

@Composable
fun TvosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    compact: Boolean = false,
) {
    TvosSurface(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier.height(if (compact) 40.dp else 46.dp),
        focusRequester = focusRequester,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 18.dp else 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 18.dp else 21.dp))
                Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
            }
            Text(
                text,
                style = if (compact) TvosType.Callout.copy(fontWeight = FontWeight.SemiBold) else TvosType.Headline,
                color = LocalContentColor.current,
                maxLines = 1
            )
        }
    }
}

@Composable
fun TvosCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    iconSize: Dp = 30.dp,
    focusRequester: FocusRequester? = null,
) {
    TvosSurface(
        onClick = onClick,
        shape = CircleShape,
        modifier = modifier.size(size),
        focusRequester = focusRequester,
        focusedScale = 1.12f,
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

/** Small status capsule with a coloured dot, used in the top-left corner. */
@Composable
fun TvosStatusPill(text: String, dot: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .glass(CircleShape)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Text(text, style = TvosType.Callout, color = TvosColors.TextPrimary, maxLines = 1)
    }
}

@Composable
fun TvosClock(modifier: Modifier = Modifier, shadow: Boolean = false) {
    val context = LocalContext.current
    val format = remember(context) { DateFormat.getTimeFormat(context) }
    var now by remember { mutableStateOf(format.format(Date())) }
    LaunchedEffect(format) {
        while (true) {
            now = format.format(Date())
            delay(5_000)
        }
    }
    val style = TvosType.Title3.copy(fontWeight = FontWeight.SemiBold)
    Text(
        now,
        style = if (shadow) style.copy(shadow = TvosTextShadow) else style,
        color = TvosColors.TextPrimary,
        modifier = modifier
    )
}

/**
 * Very slowly drifting colour fields on near-black, in the spirit of tvOS ambient backgrounds.
 * Animated values are only read inside the draw phase, so this never recomposes.
 */
@Composable
fun TvosAmbientBackground(
    modifier: Modifier = Modifier,
    palette: List<Color> = DefaultAmbientPalette,
    dimBottom: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "ambient")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 120_000, easing = LinearEasing), RepeatMode.Restart),
        label = "ambientPhase"
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(TvosColors.Background)
        val w = size.width
        val h = size.height
        val r = max(w, h) * 0.62f
        val p = phase
        val blobs = listOf(
            Offset(w * (0.22f + 0.05f * cos(p)), h * (0.30f + 0.06f * sin(p))),
            Offset(w * (0.80f + 0.04f * sin(p)), h * (0.24f + 0.05f * cos(p))),
            Offset(w * (0.58f + 0.07f * cos(p + 2.1f)), h * (0.92f + 0.03f * sin(p + 1.3f))),
        )
        blobs.forEachIndexed { i, c ->
            val color = palette[i % palette.size]
            drawCircle(
                brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center = c, radius = r),
                radius = r,
                center = c
            )
        }
        if (dimBottom) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.55f)
                )
            )
        }
    }
}

val DefaultAmbientPalette = listOf(
    Color(0xFF3A3FB8).copy(alpha = 0.55f),
    Color(0xFF0F7C86).copy(alpha = 0.42f),
    Color(0xFF7B3AB0).copy(alpha = 0.40f),
)

val StoppedAmbientPalette = listOf(
    Color(0xFF3A3A48).copy(alpha = 0.50f),
    Color(0xFF26303A).copy(alpha = 0.45f),
    Color(0xFF35303F).copy(alpha = 0.40f),
)
