package io.github.jqssun.airplay.backdrop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import io.github.jqssun.airplay.BuildConfig
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackdropPhoto(
    val id: String,
    val imageUrl: String,
    val author: String,
    val downloadLocation: String,
)

/**
 * Landscape photos from Unsplash for the home screen. One API call brings a batch that is
 * reused for an hour, images are cached on disk, and every photo is reported as used once,
 * as the Unsplash guidelines ask. That keeps it well inside the free demo rate limit.
 */
class UnsplashPhotos(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.cacheDir, "backdrop").apply { mkdirs() }
    private val poolFile = File(dir, "pool.json")
    private val prefs = app.getSharedPreferences("backdrop", Context.MODE_PRIVATE)
    private val lock = Mutex()

    val enabled: Boolean get() = BuildConfig.UNSPLASH_ACCESS_KEY.isNotEmpty()

    suspend fun pool(): List<BackdropPhoto> = withContext(Dispatchers.IO) {
        lock.withLock {
            val cached = _readPool()
            val fresh = cached != null && System.currentTimeMillis() - cached.first < POOL_TTL_MS
            if (fresh && cached!!.second.isNotEmpty()) return@withLock cached.second
            try {
                val photos = _fetch()
                if (photos.isNotEmpty()) {
                    _writePool(photos)
                    _trimCache(photos)
                    photos
                } else {
                    cached?.second.orEmpty()
                }
            } catch (e: Exception) {
                Log.w(TAG, "unsplash fetch failed", e)
                cached?.second.orEmpty()
            }
        }
    }

    /** Decoded to the TV's UI size; served from disk after the first time. */
    suspend fun load(photo: BackdropPhoto, maxWidth: Int): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(dir, "${photo.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.jpg")
        try {
            if (!file.exists() || file.length() == 0L) {
                val tmp = File(dir, file.name + ".part")
                val conn = _open(photo.imageUrl, auth = false)
                try {
                    if (conn.responseCode !in 200..299) throw IOException("image HTTP ${conn.responseCode}")
                    conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                } finally {
                    conn.disconnect()
                }
                if (!tmp.renameTo(file)) throw IOException("cache write failed")
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: Exception) {
            Log.w(TAG, "photo load failed", e)
            file.delete()
            null
        }
    }

    /** Unsplash counts a photo as used through its download endpoint; once per photo is enough. */
    suspend fun reportShown(photo: BackdropPhoto) = withContext(Dispatchers.IO) {
        val key = "shown_${photo.id}"
        if (photo.downloadLocation.isEmpty() || prefs.getBoolean(key, false)) return@withContext
        try {
            val conn = _open(photo.downloadLocation, auth = true)
            try {
                if (conn.responseCode in 200..299) prefs.edit().putBoolean(key, true).apply()
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "download ping failed", e)
        }
    }

    private fun _fetch(): List<BackdropPhoto> {
        val topic = TOPICS.random()
        val url = Uri.parse("https://api.unsplash.com/photos/random").buildUpon()
            .appendQueryParameter("count", BATCH.toString())
            .appendQueryParameter("orientation", "landscape")
            .appendQueryParameter("content_filter", "high")
            .appendQueryParameter("query", topic)
            .build().toString()
        val conn = _open(url, auth = true)
        val body = try {
            if (conn.responseCode !in 200..299) throw IOException("unsplash HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val arr = JSONArray(body)
        return (0 until arr.length()).mapNotNull { i -> _parse(arr.getJSONObject(i)) }
    }

    private fun _parse(o: JSONObject): BackdropPhoto? {
        val id = o.optString("id").ifEmpty { return null }
        val raw = o.optJSONObject("urls")?.optString("raw").orEmpty().ifEmpty { return null }
        val sep = if (raw.contains('?')) "&" else "?"
        val image = "$raw${sep}w=1920&h=1080&fit=crop&crop=entropy&q=80&fm=jpg"
        val author = o.optJSONObject("user")?.optString("name").orEmpty().trim()
        val download = o.optJSONObject("links")?.optString("download_location").orEmpty()
        return BackdropPhoto(id, image, author, download)
    }

    private fun _readPool(): Pair<Long, List<BackdropPhoto>>? = runCatching {
        if (!poolFile.exists()) return null
        val o = JSONObject(poolFile.readText())
        val arr = o.getJSONArray("photos")
        o.getLong("at") to (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            BackdropPhoto(p.getString("id"), p.getString("image"), p.optString("author"), p.optString("download"))
        }
    }.getOrNull()

    private fun _writePool(photos: List<BackdropPhoto>) {
        val arr = JSONArray()
        photos.forEach {
            arr.put(JSONObject().put("id", it.id).put("image", it.imageUrl).put("author", it.author).put("download", it.downloadLocation))
        }
        poolFile.writeText(JSONObject().put("at", System.currentTimeMillis()).put("photos", arr).toString())
    }

    private fun _trimCache(keep: List<BackdropPhoto>) {
        val names = keep.map { "${it.id.filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' }}.jpg" }.toSet()
        val photos = dir.listFiles { f -> f.name.endsWith(".jpg") || f.name.endsWith(".part") }.orEmpty()
        // keep the newest batch plus a few older ones for a quick start without network
        photos.filter { it.name !in names }.sortedByDescending { it.lastModified() }.drop(8).forEach { it.delete() }
    }

    private fun _open(url: String, auth: Boolean): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept-Version", "v1")
            if (auth) setRequestProperty("Authorization", "Client-ID ${BuildConfig.UNSPLASH_ACCESS_KEY}")
        }

    companion object {
        private const val TAG = "UnsplashPhotos"
        private const val BATCH = 15
        private const val POOL_TTL_MS = 60 * 60 * 1000L
        private val TOPICS = listOf("landscape", "mountains", "ocean", "aerial landscape", "forest", "desert", "lake", "coast")
    }
}
