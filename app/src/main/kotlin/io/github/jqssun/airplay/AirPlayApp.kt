package io.github.jqssun.airplay

import android.app.Application
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AirPlayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        _adoptDeviceName()
        _cleanStoredName()
    }

    // names saved by older builds may still carry letters the iPhone ignores
    private fun _cleanStoredName() {
        val prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
        if (!prefs.contains(Prefs.SERVER_NAME.key)) return
        val stored = Prefs.SERVER_NAME.read(prefs)
        if (!AirPlayName.isClean(stored)) Prefs.SERVER_NAME.write(prefs, AirPlayName.sanitize(stored))
    }

    // first run: advertise under the TV's own name ("Living Room", "BRAVIA") instead of a generic default
    private fun _adoptDeviceName() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
        val prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
        if (prefs.contains(Prefs.SERVER_NAME.key)) return
        val name = runCatching { Settings.Global.getString(contentResolver, Settings.Global.DEVICE_NAME) }
            .getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
        Prefs.SERVER_NAME.write(prefs, AirPlayName.sanitize(name))
    }
}
