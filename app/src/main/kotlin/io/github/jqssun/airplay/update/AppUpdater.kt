package io.github.jqssun.airplay.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import io.github.jqssun.airplay.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val build: Int, val apkUrl: String, val sizeBytes: Long) : UpdateState
    data class Downloading(val build: Int, val progress: Float) : UpdateState
    /** Handed to the system installer; the app restarts once it is done. */
    data class Installing(val build: Int) : UpdateState
    data object NeedsPermission : UpdateState
    data class Failed(val reason: String) : UpdateState
}

/**
 * Updates straight from the fork's GitHub releases. Every CI build is published as the
 * latest release with tag `tv-<run number>`, and the same number is baked into the APK,
 * so "newer" is a plain integer comparison.
 */
object AppUpdater {
    private const val TAG = "AppUpdater"
    private const val PREFS = "updater"
    private const val KEY_LAST_CHECK = "last_check"
    const val KEY_STARTED_AT = "install_started_at"
    private const val AUTO_CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
    private const val APK_NAME = "airplay-tv.apk"

    val currentBuild: Int get() = BuildConfig.TV_BUILD
    val enabled: Boolean get() = BuildConfig.UPDATE_REPO.isNotEmpty() && BuildConfig.TV_BUILD > 0

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var lastAvailable: UpdateState.Available? = null

    /** Quiet check at most every few hours, for the hint on the home screen. */
    fun autoCheck(context: Context) {
        if (!enabled) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        if (_state.value !is UpdateState.Idle && _state.value !is UpdateState.UpToDate) return
        if (System.currentTimeMillis() - last < AUTO_CHECK_EVERY_MS && _state.value is UpdateState.UpToDate) return
        check(context)
    }

    fun check(context: Context) {
        if (!enabled) return
        if (job?.isActive == true) return
        val app = context.applicationContext
        job = scope.launch {
            _state.value = UpdateState.Checking
            _state.value = try {
                val release = _fetchLatest()
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
                if (release != null && release.build > currentBuild) {
                    UpdateState.Available(release.build, release.apkUrl, release.size).also { lastAvailable = it }
                } else {
                    UpdateState.UpToDate
                }
            } catch (e: Exception) {
                Log.w(TAG, "update check failed", e)
                UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    /** Downloads the APK into an installer session and asks the system to install it. */
    fun install(context: Context) {
        val available = _state.value as? UpdateState.Available ?: return
        if (job?.isActive == true) return
        val app = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission
            _openUnknownSourcesSettings(context)
            return
        }
        job = scope.launch {
            _state.value = UpdateState.Downloading(available.build, 0f)
            val installer = app.packageManager.packageInstaller
            var sessionId = -1
            try {
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(app.packageName)
                    if (available.sizeBytes > 0) setSize(available.sizeBytes)
                    // once this app is the installer of record, later updates go through without a prompt
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }
                sessionId = installer.createSession(params)
                installer.openSession(sessionId).use { session ->
                    val conn = _open(available.apkUrl, accept = "application/octet-stream")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: available.sizeBytes
                    conn.inputStream.use { input ->
                        session.openWrite(APK_NAME, 0, if (total > 0) total else -1).use { out ->
                            val buf = ByteArray(64 * 1024)
                            var done = 0L
                            var lastShown = 0f
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                                done += n
                                if (total > 0) {
                                    val p = (done.toFloat() / total).coerceIn(0f, 1f)
                                    if (p - lastShown >= 0.01f) {
                                        lastShown = p
                                        _state.value = UpdateState.Downloading(available.build, p)
                                    }
                                }
                            }
                            session.fsync(out)
                        }
                    }
                    conn.disconnect()
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                        .putLong(KEY_STARTED_AT, System.currentTimeMillis()).commit()
                    _state.value = UpdateState.Installing(available.build)
                    val callback = Intent(app, UpdateReceiver::class.java).setAction(UpdateReceiver.ACTION_STATUS)
                    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                    val pi = PendingIntent.getBroadcast(app, sessionId, callback, flags)
                    session.commit(pi.intentSender)
                }
            } catch (e: Exception) {
                Log.w(TAG, "update install failed", e)
                if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
                _state.value = UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    internal fun onInstallFailed(message: String?) {
        _state.value = UpdateState.Failed(message ?: "install failed")
    }

    /** The user backed out of the system prompt: offer the same update again. */
    internal fun onInstallCancelled() {
        lastAvailable?.let { _state.value = it }
    }

    /** User came back from the "unknown apps" screen; carry on if they allowed it. */
    fun resumeAfterPermission(context: Context) {
        if (_state.value !is UpdateState.NeedsPermission) return
        val available = lastAvailable ?: return
        _state.value = available
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
        if (allowed) install(context)
    }

    fun wasStartedRecently(context: Context, withinMs: Long = 10 * 60 * 1000L): Boolean {
        val at = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_STARTED_AT, 0L)
        return at > 0 && System.currentTimeMillis() - at < withinMs
    }

    fun clearStarted(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_STARTED_AT).apply()
    }

    private data class Release(val build: Int, val apkUrl: String, val size: Long)

    private fun _fetchLatest(): Release? {
        val conn = _open("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest", accept = "application/vnd.github+json")
        val body = try {
            if (conn.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (conn.responseCode !in 200..299) throw IOException("GitHub HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
        val json = JSONObject(body)
        val build = json.optString("tag_name").removePrefix("tv-").toIntOrNull() ?: return null
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.optString("name") == APK_NAME) {
                return Release(build, a.getString("browser_download_url"), a.optLong("size", -1L))
            }
        }
        return null
    }

    private fun _open(url: String, accept: String): HttpURLConnection {
        var current = URL(url)
        // GitHub sends release downloads to another host; follow by hand to be safe
        repeat(5) {
            val conn = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", "AirPlayTV/${BuildConfig.TV_BUILD}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val next = conn.getHeaderField("Location") ?: throw IOException("redirect without location")
                conn.disconnect()
                current = URL(current, next)
            } else {
                return conn
            }
        }
        throw IOException("too many redirects")
    }

    private fun _openUnknownSourcesSettings(context: Context) {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
            }
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in intents) {
            try {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: Exception) {
            }
        }
    }
}
