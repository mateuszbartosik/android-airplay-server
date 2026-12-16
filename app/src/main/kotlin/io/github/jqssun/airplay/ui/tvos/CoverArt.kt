package io.github.jqssun.airplay.ui.tvos

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.palette.graphics.Palette
import kotlin.math.abs

/**
 * Three colours for the record and the background, taken from the cover:
 * the strongest colour, a light partner and a deep one.
 */
fun extractCoverColors(bitmap: Bitmap): CoverColors {
    val p = Palette.from(bitmap.software()).maximumColorCount(24).generate()
    val main = (p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch)?.rgb?.let { Color(it) }
        ?: return CoverColors.Default
    val light = (p.lightVibrantSwatch ?: p.lightMutedSwatch)?.rgb?.let { Color(it) }
        ?.takeIf { it.distanceTo(main) > 0.12f } ?: lerp(main, Color.White, 0.45f)
    val deep = (p.darkVibrantSwatch ?: p.darkMutedSwatch)?.rgb?.let { Color(it) }
        ?.takeIf { it.distanceTo(main) > 0.12f } ?: lerp(main, Color.Black, 0.45f)
    return CoverColors(main, light, deep)
}

private fun Color.distanceTo(o: Color): Float = abs(red - o.red) + abs(green - o.green) + abs(blue - o.blue)

/**
 * A small, heavily blurred copy of the cover. Scaled up with bilinear filtering it looks like a
 * huge gaussian blur, without paying for a full-screen blur on every frame of the drift.
 */
fun softBlur(src: Bitmap, size: Int = 96, radius: Int = 6, passes: Int = 3): Bitmap {
    val small = Bitmap.createScaledBitmap(src.software(), size, size, true)
    val px = IntArray(size * size)
    small.getPixels(px, 0, size, 0, 0, size, size)
    val tmp = IntArray(px.size)
    repeat(passes) {
        boxBlur(px, tmp, size, size, radius, horizontal = true)
        boxBlur(tmp, px, size, size, radius, horizontal = false)
    }
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    out.setPixels(px, 0, size, 0, 0, size, size)
    return out
}

private fun Bitmap.software(): Bitmap =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && config == Bitmap.Config.HARDWARE) {
        copy(Bitmap.Config.ARGB_8888, false)
    } else {
        this
    }

private fun boxBlur(input: IntArray, output: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val div = 2 * r + 1
    for (line in 0 until lines) {
        fun at(i: Int): Int {
            val k = i.coerceIn(0, len - 1)
            return input[if (horizontal) line * w + k else k * w + line]
        }
        var sa = 0; var sr = 0; var sg = 0; var sb = 0
        for (i in -r..r) {
            val c = at(i)
            sa += c ushr 24; sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
        }
        for (i in 0 until len) {
            val idx = if (horizontal) line * w + i else i * w + line
            output[idx] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
            val add = at(i + r + 1)
            val sub = at(i - r)
            sa += (add ushr 24) - (sub ushr 24)
            sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
            sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
            sb += (add and 0xFF) - (sub and 0xFF)
        }
    }
}
