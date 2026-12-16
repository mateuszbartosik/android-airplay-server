package io.github.jqssun.airplay.ui.tvos

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.jqssun.airplay.R
import io.github.jqssun.airplay.ui.requestFocusUntilLanded
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class TvosNowPlayingState(
    val title: String,
    val artist: String,
    val album: String,
    val cover: ImageBitmap?,
    /** Small, pre-blurred copy of the cover for the moving background. */
    val coverBlur: ImageBitmap? = null,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    /** Show the artwork as a spinning record instead of a flat cover. */
    val vinyl: Boolean = false,
    val vinylStyle: VinylStyle = VinylStyle.BLACK,
    /** Colours picked from the cover, used by the coloured record styles and the background. */
    val colors: CoverColors = CoverColors.Default,
    /** Stable per album, so a splatter pattern doesn't change between songs. */
    val vinylSeed: Int = 0,
    /** New every time Liquid comes up, so each pour looks different. */
    val liquidSeed: Int = 1,
)

data class CoverColors(val primary: Color, val secondary: Color, val tertiary: Color) {
    companion object {
        val Default = CoverColors(Color(0xFFDC5C38), Color(0xFFF5CC66), Color(0xFF8E2B5E))
    }
}

/** Record variants, like the pressings you'd find on a collector's shelf. */
enum class VinylStyle { BLACK, COVER_COLOR, CLEAR, MARBLE, SPLATTER, LIQUID, SPLIT, TRICOLOR, PICTURE }

/** Full-screen "Now Playing", modelled on the tvOS Music player: moving blurred artwork behind, big cover on the left. */
@Composable
fun TvosNowPlayingScreen(
    state: TvosNowPlayingState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleVinyl: () -> Unit = {},
    onNextVinylStyle: () -> Unit = {},
) {
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { playFocus.requestFocusUntilLanded(attempts = 20) }

    val primary by animateColorAsState(state.colors.primary, tween(600), label = "vinylPrimary")
    val secondary by animateColorAsState(state.colors.secondary, tween(600), label = "vinylSecondary")
    val tertiary by animateColorAsState(state.colors.tertiary, tween(600), label = "vinylTertiary")

    Box(modifier = Modifier.fillMaxSize().background(TvosColors.Background)) {
        Crossfade(targetState = state.coverBlur, animationSpec = tween(900), label = "npBackground") { blur ->
            if (blur != null) {
                DriftingArtwork(blur, secondary, tertiary)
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
            Artwork(
                cover = state.cover,
                vinyl = state.vinyl,
                spinning = state.vinyl && state.playing,
                style = state.vinylStyle,
                colors = CoverColors(primary, secondary, tertiary),
                seed = state.vinylSeed,
                liquidSeed = state.liquidSeed
            )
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
                    Spacer(Modifier.width(4.dp))
                    TvosCircleButton(
                        icon = if (state.vinyl) Icons.Rounded.Image else Icons.Rounded.Album,
                        contentDescription = stringResource(
                            if (state.vinyl) R.string.tvos_cd_show_cover else R.string.tvos_cd_show_vinyl
                        ),
                        onClick = onToggleVinyl,
                        size = 52.dp,
                        iconSize = 26.dp
                    )
                    if (state.vinyl) {
                        TvosCircleButton(
                            icon = Icons.Rounded.Palette,
                            contentDescription = stringResource(
                                R.string.tvos_cd_vinyl_style,
                                vinylStyleName(state.vinylStyle)
                            ),
                            onClick = onNextVinylStyle,
                            size = 52.dp,
                            iconSize = 26.dp
                        )
                    }
                }
            }
        }
    }
}

/**
 * The blurred cover drifts, turns and breathes very slowly, with two soft colour pools from the
 * cover wandering on top. Everything is moved in the graphics layer or the draw phase,
 * so nothing recomposes while it plays.
 */
@Composable
private fun DriftingArtwork(blur: ImageBitmap, b: Color, c: Color) {
    val transition = rememberInfiniteTransition(label = "npDrift")
    val t1 by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift1"
    )
    val t2 by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(17_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift2"
    )
    val t3 by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(13_000, easing = LinearEasing), RepeatMode.Reverse), label = "drift3"
    )
    val saturate = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.15f) }) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        // A square as wide as the screen's diagonal plus the longest drift covers every corner
        // at any angle; a screen-shaped layer leaves black wedges when it turns.
        val shift = DRIFT_FRAMES.maxOf { hypot(it[0] * maxWidth.value, it[1] * maxHeight.value) }
        val side = (hypot(maxWidth.value, maxHeight.value) + 2f * shift + 8f).dp
        Image(
            bitmap = blur,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            colorFilter = saturate,
            modifier = Modifier
                .align(Alignment.Center)
                .requiredSize(side)
                .graphicsLayer {
                    val k = keyframes(t1, DRIFT_FRAMES)
                    scaleX = k[3]
                    scaleY = k[3]
                    translationX = k[0] * w
                    translationY = k[1] * h
                    rotationZ = k[2]
                }
        )
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / 1280f
            fun pool(color: Color, alpha: Float, x: Float, y: Float, d: Float, s: Float) {
                val r = (d / 2f + 150f) * u * s
                val center = Offset(x * u, y * u)
                drawCircle(
                    Brush.radialGradient(
                        0f to color.copy(alpha = alpha),
                        0.45f to color.copy(alpha = alpha * 0.55f),
                        1f to color.copy(alpha = 0f),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
            val e2 = smooth(t2)
            val e3 = smooth(t3)
            // drift3: 0 -> (420,-180) x1.3 -> (180,120) x0.85
            val (x2, y2, s2) = twoStep(e2, floatArrayOf(0f, 0f, 1f), floatArrayOf(420f, -180f, 1.3f), floatArrayOf(180f, 120f, 0.85f))
            pool(b, 0.45f, -80f + 280f + x2, 360f + 280f + y2, 560f, s2)
            // drift2: 0 -> (-460,240) x1.35 -> (-160,-140) x0.85
            val (x3, y3, s3) = twoStep(e3, floatArrayOf(0f, 0f, 1f), floatArrayOf(-460f, 240f, 1.35f), floatArrayOf(-160f, -140f, 0.85f))
            pool(c, 0.55f, 640f + 320f + x3, -80f + 320f + y3, 640f, s3)
            drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.65f))))
        }
    }
}

// translateX (fraction of width), translateY (fraction of height), rotation (deg), scale
private val DRIFT_FRAMES = arrayOf(
    floatArrayOf(0f, 0f, 0f, 1f),
    floatArrayOf(0.09f, -0.07f, 20f, 1.18f),
    floatArrayOf(-0.06f, 0.05f, -12f, 1.1f),
    floatArrayOf(-0.08f, -0.04f, -24f, 1.15f),
)

private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

/** Evenly spaced keyframes with ease-in-out inside each segment, like CSS keyframes. */
private fun keyframes(t: Float, frames: Array<FloatArray>): FloatArray {
    val segs = frames.size - 1
    val pos = (t.coerceIn(0f, 1f) * segs)
    val i = pos.toInt().coerceAtMost(segs - 1)
    val f = smooth(pos - i)
    val a = frames[i]
    val b = frames[i + 1]
    return FloatArray(a.size) { k -> a[k] + (b[k] - a[k]) * f }
}

private fun twoStep(t: Float, a: FloatArray, b: FloatArray, c: FloatArray): Triple<Float, Float, Float> {
    val v = keyframes(t, arrayOf(a, b, c))
    return Triple(v[0], v[1], v[2])
}

// Label covers about a third of a 12" record, like a real center label.
private const val LABEL_FRACTION = 0.35f
// 33 1/3 rpm in degrees per second
private const val SPIN_DEG_PER_SEC = 200f

/**
 * Album art that can morph into a vinyl record: the cover shrinks into the center label
 * while the disc grows behind it. The record turns only while music is playing and
 * spins up and winds down smoothly. The light on the vinyl stays put, like on a real deck.
 */
@Composable
private fun Artwork(
    cover: ImageBitmap?,
    vinyl: Boolean,
    spinning: Boolean,
    style: VinylStyle,
    colors: CoverColors,
    seed: Int,
    liquidSeed: Int,
) {
    val t by animateFloatAsState(
        targetValue = if (vinyl) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "vinylMorph"
    )
    // a picture disc carries the art itself, so the label fades away
    val labelAlpha by animateFloatAsState(
        targetValue = if (vinyl && style == VinylStyle.PICTURE) 0f else 1f,
        animationSpec = tween(500),
        label = "labelAlpha"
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
                        }
                ) {
                    VinylDisc(style, colors, cover, seed, liquidSeed, Modifier.fillMaxSize())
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
                        alpha = labelAlpha
                        shadowElevation = 14.dp.toPx() * (1f - t)
                        shape = RoundedCornerShape(percent = corner)
                        clip = true
                    }
                    .background(
                        if (cover == null) lerp(TvosColors.PanelRaised, colors.primary, t) else Color.Black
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

/**
 * The record itself in the chosen [style]: the material, then grooves, track gaps and rim.
 * Coloured pressings are a little see-through, so the background glows through them.
 * Drawn once; the spin happens in the parent's graphics layer.
 */
@Composable
private fun VinylDisc(
    style: VinylStyle,
    colors: CoverColors,
    cover: ImageBitmap?,
    seed: Int,
    liquidSeed: Int,
    modifier: Modifier,
) {
    val see = style == VinylStyle.CLEAR || style == VinylStyle.SPLATTER
    Box(modifier.graphicsLayer { alpha = if (see) 1f else 0.82f }) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = center
            clipPath(Path().apply { addOval(Rect(c, r)) }) {
                drawBase(style, colors, cover, seed, liquidSeed, r, c)
            }
        }
        if (style == VinylStyle.LIQUID) {
            LiquidLayer(colors, liquidSeed)
        }
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            clipPath(Path().apply { addOval(Rect(center, r)) }) {
                drawSurface(style, colors, liquidSeed, r, center)
            }
        }
    }
}

private fun DrawScope.drawBase(
    style: VinylStyle,
    colors: CoverColors,
    cover: ImageBitmap?,
    seed: Int,
    liquidSeed: Int,
    r: Float,
    c: Offset,
) {
    val a = colors.primary
    val b = colors.secondary
    val t = colors.tertiary
    when (style) {
        VinylStyle.BLACK -> drawCircle(
            Brush.radialGradient(0f to Color(0xFF1B1B1F), 0.5f to Color(0xFF0C0C0E), 1f to Color(0xFF060607), center = c, radius = r),
            r, c
        )
        VinylStyle.COVER_COLOR -> drawCircle(
            Brush.radialGradient(0f to a.shade(1.1f), 0.55f to a, 1f to a.shade(0.72f), center = c, radius = r),
            r, c
        )
        VinylStyle.CLEAR -> {
            val tint = lerp(a, Color.White, 0.3f)
            drawCircle(
                Brush.radialGradient(
                    0f to tint.copy(alpha = 0.16f), 0.6f to tint.copy(alpha = 0.26f), 1f to tint.copy(alpha = 0.42f),
                    center = c, radius = r
                ),
                r, c
            )
        }
        VinylStyle.MARBLE -> {
            drawCircle(
                Brush.sweepGradient(
                    0.00f to a, 0.12f to b, 0.22f to a, 0.38f to a.shade(0.78f), 0.50f to b,
                    0.63f to a, 0.78f to b.shade(0.9f), 0.90f to a, 1.00f to a,
                    center = c
                ),
                r, c
            )
            drawCircle(
                Brush.radialGradient(
                    0.35f to b.copy(alpha = 0f), 0.50f to b.copy(alpha = 0.35f), 0.62f to a.copy(alpha = 0f),
                    0.86f to a.shade(0.7f).copy(alpha = 0.45f), 1.00f to a.copy(alpha = 0f),
                    center = c, radius = r
                ),
                r, c
            )
        }
        VinylStyle.SPLATTER -> {
            val base = Color(0xFFECEDF1)
            drawCircle(
                Brush.radialGradient(
                    0f to base.copy(alpha = 0.34f), 0.6f to base.copy(alpha = 0.24f), 1f to base.copy(alpha = 0.36f),
                    center = c, radius = r
                ),
                r, c
            )
            drawSplatter(a, b, seed, r, c)
        }
        VinylStyle.LIQUID -> {
            val (base, _) = liquidColors(colors, liquidSeed)
            drawCircle(
                Brush.radialGradient(0f to base.shade(1.25f), 0.6f to base, 1f to base.shade(0.78f), center = c, radius = r),
                r, c
            )
        }
        VinylStyle.SPLIT -> {
            val box = Size(r * 2, r * 2)
            val topLeft = Offset(c.x - r, c.y - r)
            drawArc(a, startAngle = 90f, sweepAngle = 180f, useCenter = true, topLeft = topLeft, size = box)
            drawArc(b, startAngle = 270f, sweepAngle = 180f, useCenter = true, topLeft = topLeft, size = box)
            drawPressingShade(r, c)
        }
        VinylStyle.TRICOLOR -> {
            val box = Size(r * 2, r * 2)
            val topLeft = Offset(c.x - r, c.y - r)
            drawArc(a, startAngle = -90f, sweepAngle = 120f, useCenter = true, topLeft = topLeft, size = box)
            drawArc(b, startAngle = 30f, sweepAngle = 120f, useCenter = true, topLeft = topLeft, size = box)
            drawArc(t, startAngle = 150f, sweepAngle = 120f, useCenter = true, topLeft = topLeft, size = box)
            drawPressingShade(r, c)
        }
        VinylStyle.PICTURE -> {
            if (cover != null) {
                val side = (r * 2).roundToInt()
                val src = cover
                val s = minOf(src.width, src.height)
                drawImage(
                    image = src,
                    srcOffset = IntOffset((src.width - s) / 2, (src.height - s) / 2),
                    srcSize = IntSize(s, s),
                    dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()),
                    dstSize = IntSize(side, side),
                    filterQuality = FilterQuality.High
                )
            } else {
                drawCircle(Brush.linearGradient(listOf(b, a, t), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r)), r, c)
            }
            // the clear plastic rim around the printed art
            drawCircle(
                Brush.radialGradient(0.925f to Color.Transparent, 0.93f to Color(0xFFDCDEE4).copy(alpha = 0.28f), center = c, radius = r),
                r, c
            )
        }
    }
}

/** Soft light in the middle and shade at the edge that sell a flat colour as pressed plastic. */
private fun DrawScope.drawPressingShade(r: Float, c: Offset) {
    drawCircle(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.08f), 0.6f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.28f),
            center = c, radius = r
        ),
        r, c
    )
}

/** Grooves, the gaps between tracks and the rim. Light lines read on dark vinyl, dark lines on colour. */
private fun DrawScope.drawSurface(style: VinylStyle, colors: CoverColors, liquidSeed: Int, r: Float, c: Offset) {
    val groove = when (style) {
        VinylStyle.PICTURE -> Color.White.copy(alpha = 0.035f)
        VinylStyle.BLACK, VinylStyle.LIQUID -> Color.White.copy(alpha = 0.045f)
        VinylStyle.CLEAR, VinylStyle.SPLATTER -> Color.White.copy(alpha = 0.07f)
        else -> Color.Black.copy(alpha = 0.09f)
    }
    val gap = when (style) {
        VinylStyle.BLACK -> 0.55f
        VinylStyle.PICTURE -> 0.12f
        else -> 0.22f
    }
    val hair = Stroke(width = max(1f, r / 230f))
    val step = r / 75f
    var rr = r * LABEL_FRACTION
    while (rr < r * 0.985f) {
        drawCircle(color = groove, radius = rr, center = c, style = hair)
        rr += step
    }
    listOf(0.52f, 0.63f, 0.74f, 0.86f).forEach { f ->
        drawCircle(color = Color.Black.copy(alpha = gap), radius = r * f, center = c, style = Stroke(width = r * 0.009f))
    }
    when (style) {
        VinylStyle.LIQUID -> {
            // the poured colour runs round the outer edge
            val (_, blob) = liquidColors(colors, liquidSeed)
            drawCircle(
                Brush.radialGradient(
                    0.935f to Color.Transparent, 0.96f to blob.copy(alpha = 0.85f), 1f to blob,
                    center = c, radius = r
                ),
                r, c
            )
        }
        VinylStyle.PICTURE -> drawCircle(
            Brush.radialGradient(
                0.925f to Color.Transparent, 0.93f to Color.White.copy(alpha = 0.22f), 0.99f to Color.White.copy(alpha = 0.08f),
                center = c, radius = r
            ),
            r, c
        )
        else -> Unit
    }
    val dark = style == VinylStyle.BLACK || style == VinylStyle.LIQUID
    drawCircle(
        color = Color.White.copy(alpha = if (dark) 0.10f else 0.22f),
        radius = r - 1f, center = c, style = Stroke(width = 1.5f)
    )
}

/**
 * Paint flung outward from the label: a ring of the cover colour bursting around it, long
 * streaks pointing away from the centre, then fine droplets. Like a real splatter pressing.
 */
private fun DrawScope.drawSplatter(a: Color, b: Color, seed: Int, r: Float, c: Offset) {
    val rnd = Random(seed)
    val d = r * 2f
    val pal = listOf(
        Color(0xF20E0E10) to 32, Color.White.copy(alpha = 0.95f) to 24, Color(0xEBBABCC2) to 16, a to 18, b to 10,
    )
    fun pick(): Color {
        var x = rnd.nextFloat() * 100f
        for ((col, w) in pal) {
            x -= w
            if (x < 0) return col
        }
        return pal[0].first
    }
    fun streak(distPct: Float, ang: Float, lenPct: Float, widPct: Float, col: Color) {
        val p = Offset(c.x + cos(ang) * distPct / 100f * d, c.y + sin(ang) * distPct / 100f * d)
        val w = widPct / 100f * d
        val h = lenPct / 100f * d
        rotate(degrees = ang * 180f / PI.toFloat() - 90f, pivot = p) {
            drawOval(col, topLeft = Offset(p.x - w / 2f, p.y - h / 2f), size = Size(w, h))
        }
    }
    val tau = 2f * PI.toFloat()
    repeat(80) { streak(18f + rnd.nextFloat() * 9f, rnd.nextFloat() * tau, 3f + rnd.nextFloat() * 8f, 1.6f + rnd.nextFloat() * 2.6f, a) }
    repeat(170) {
        val len = 1.2f + rnd.nextFloat().pow(2) * 10f
        streak(20f + sqrt(rnd.nextFloat()) * 29f, rnd.nextFloat() * tau, len, len * (0.16f + rnd.nextFloat() * 0.24f), pick())
    }
    repeat(90) {
        val sz = 0.4f + rnd.nextFloat() * 1.2f
        streak(19f + sqrt(rnd.nextFloat()) * 30f, rnd.nextFloat() * tau, sz, sz, pick())
    }
}

/** Base and poured colour for Liquid; the fourth kind swaps them, like a negative. */
private fun liquidColors(colors: CoverColors, seed: Int): Pair<Color, Color> {
    val all = listOf(colors.primary, colors.secondary, colors.tertiary)
    val dark = all.minBy { it.luma() }.shade(0.85f)
    val light = lerp(all.maxBy { it.luma() }, Color.White, 0.15f)
    return if (seed % 4 == 3) light to dark else dark to light
}

private class Blob(val x: Float, val y: Float, val size: Float)

/** Pools, drops, a pour, or a negative; built from overlapping circles the goo effect melts together. */
private fun liquidBlobs(seed: Int): List<Blob> {
    var s = ((seed.toLong() * 7919L) % 2147483647L).let { if (it == 0L) 1L else it }
    fun rnd(): Float {
        s = (s * 16807L) % 2147483647L
        return ((s - 1).toDouble() / 2147483646.0).toFloat()
    }
    val out = ArrayList<Blob>()
    fun put(x: Float, y: Float, sz: Float) = out.add(Blob(x, y, sz))
    fun polar(d: Float, a: Float) = Offset(50f + cos(a) * d, 50f + sin(a) * d)
    val tau = 6.2832f
    fun blob(x: Float, y: Float, r: Float, parts: Int) {
        put(x, y, r)
        repeat(parts) {
            val b = rnd() * tau
            val o = r * (0.3f + rnd() * 0.35f)
            put(x + cos(b) * o, y + sin(b) * o, r * (0.45f + rnd() * 0.4f))
        }
    }
    when (seed % 4) {
        1 -> repeat(46) {
            val p = polar(21f + rnd() * 27f, rnd() * tau)
            put(p.x, p.y, 2.5f + rnd().pow(1.5f) * 8f)
        }
        2 -> {
            val a0 = rnd() * tau
            repeat(16) {
                val p = polar(30f + rnd() * 18f, a0 + (rnd() - 0.5f) * 2.2f)
                blob(p.x, p.y, 9f + rnd() * 12f, 3)
            }
            repeat(18) {
                val p = polar(21f + rnd() * 27f, a0 + (rnd() - 0.5f) * 3.6f)
                put(p.x, p.y, 2.2f + rnd() * 4f)
            }
        }
        else -> {
            repeat(13) {
                val p = polar(24f + rnd() * 20f, rnd() * tau)
                blob(p.x, p.y, 7f + rnd() * 11f, 4)
            }
            repeat(30) {
                val p = polar(21f + rnd() * 27f, rnd() * tau)
                put(p.x, p.y, 2.2f + rnd().pow(2) * 4f)
            }
        }
    }
    return out
}

/**
 * Liquid's poured colour. The circles are blurred and then given a hard alpha edge,
 * which melts neighbours into one glossy puddle (the classic "goo" trick).
 */
@Composable
private fun LiquidLayer(colors: CoverColors, seed: Int) {
    val blobs = remember(seed) { liquidBlobs(seed) }
    val (_, blobColor) = liquidColors(colors, seed)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePx = constraints.maxWidth.toFloat()
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = 0.78f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val radius = sidePx * 0.022f
                        val blur = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.DECAL)
                        val goo = ColorMatrixColorFilter(
                            floatArrayOf(
                                1f, 0f, 0f, 0f, 0f,
                                0f, 1f, 0f, 0f, 0f,
                                0f, 0f, 1f, 0f, 0f,
                                0f, 0f, 0f, 20f, -8f * 255f,
                            )
                        )
                        renderEffect = RenderEffect.createColorFilterEffect(goo, blur).asComposeRenderEffect()
                    }
                }
        ) {
            val r = size.minDimension / 2f
            clipPath(Path().apply { addOval(Rect(center, r)) }) {
                val d = r * 2f
                val ox = center.x - r
                val oy = center.y - r
                blobs.forEach { bl ->
                    drawCircle(blobColor, radius = bl.size / 200f * d, center = Offset(ox + bl.x / 100f * d, oy + bl.y / 100f * d))
                }
            }
        }
    }
}

private fun Color.shade(f: Float): Color =
    Color((red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f), alpha)

private fun Color.luma(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

@Composable
fun vinylStyleName(style: VinylStyle): String = stringResource(
    when (style) {
        VinylStyle.BLACK -> R.string.tvos_vinyl_black
        VinylStyle.COVER_COLOR -> R.string.tvos_vinyl_cover_color
        VinylStyle.CLEAR -> R.string.tvos_vinyl_clear
        VinylStyle.MARBLE -> R.string.tvos_vinyl_marble
        VinylStyle.SPLATTER -> R.string.tvos_vinyl_splatter
        VinylStyle.LIQUID -> R.string.tvos_vinyl_liquid
        VinylStyle.SPLIT -> R.string.tvos_vinyl_split
        VinylStyle.TRICOLOR -> R.string.tvos_vinyl_tricolor
        VinylStyle.PICTURE -> R.string.tvos_vinyl_picture
    }
)

/** Two soft reflections on opposite sides, on the vinyl only; they do not rotate with the record. */
private fun DrawScope.drawVinylSheen() {
    val r = size.minDimension / 2f
    val inner = r * 0.356f
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to Color.Transparent,
            0.06f to Color.White.copy(alpha = 0.11f),
            0.14f to Color.Transparent,
            0.50f to Color.Transparent,
            0.56f to Color.White.copy(alpha = 0.08f),
            0.64f to Color.Transparent,
            1.00f to Color.Transparent,
            center = center
        ),
        radius = (r + inner) / 2f,
        center = center,
        style = Stroke(width = r - inner)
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

internal fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
