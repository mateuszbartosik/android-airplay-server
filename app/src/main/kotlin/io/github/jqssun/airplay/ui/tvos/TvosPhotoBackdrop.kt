package io.github.jqssun.airplay.ui.tvos

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import io.github.jqssun.airplay.backdrop.BackdropPhoto
import io.github.jqssun.airplay.backdrop.UnsplashPhotos
import kotlinx.coroutines.delay

/** What the home screen shows behind the receiver name, and who took it. */
@Stable
class PhotoBackdropState {
    var image by mutableStateOf<ImageBitmap?>(null)
        internal set
    var author by mutableStateOf<String?>(null)
        internal set
}

private const val PHOTO_HOLD_MS = 15_000L
private const val PHOTO_FADE_MS = 1_400

/**
 * Rotates a fresh landscape photo every 15 seconds with a slow crossfade, Apple TV style.
 * Without an Unsplash key, or offline, the ambient colour fields stay on instead.
 */
@Composable
fun TvosPhotoBackdrop(state: PhotoBackdropState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val photos = remember(context) { UnsplashPhotos(context) }
    val widthPx = remember(context) { context.resources.displayMetrics.widthPixels.coerceIn(1280, 1920) }

    LaunchedEffect(photos) {
        if (!photos.enabled) return@LaunchedEffect
        var queue = ArrayDeque<BackdropPhoto>()
        var lastId: String? = null
        while (true) {
            if (queue.isEmpty()) {
                val pool = photos.pool()
                if (pool.isEmpty()) {
                    delay(60_000)
                    continue
                }
                queue = ArrayDeque(pool.shuffled().let { list ->
                    // don't open a new round with the photo that is already on screen
                    if (list.size > 1 && list.first().id == lastId) list.drop(1) + list.first() else list
                })
            }
            val next = queue.removeFirst()
            val bitmap = photos.load(next, widthPx)
            if (bitmap == null) {
                delay(5_000)
                continue
            }
            state.image = bitmap.asImageBitmap()
            state.author = next.author.ifEmpty { null }
            lastId = next.id
            photos.reportShown(next)
            delay(PHOTO_HOLD_MS)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        TvosAmbientBackground(dimBottom = false)
        Crossfade(
            targetState = state.image,
            animationSpec = tween(PHOTO_FADE_MS),
            label = "backdropPhoto"
        ) { img ->
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // keeps the name and the clock readable on any photo
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.22f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f),
                    )
                )
        )
    }
}
