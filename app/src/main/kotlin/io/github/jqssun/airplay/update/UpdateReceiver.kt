package io.github.jqssun.airplay.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat

/** Result of an installer session started by [AppUpdater]. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        Log.i(TAG, "installer status $status ${message.orEmpty()}")
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm == null) {
                    AppUpdater.onInstallFailed(message)
                    return
                }
                try {
                    context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    AppUpdater.onInstallFailed(e.message)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the new version takes over from here
            PackageInstaller.STATUS_FAILURE_ABORTED -> AppUpdater.onInstallCancelled()
            else -> AppUpdater.onInstallFailed(message)
        }
    }

    companion object {
        private const val TAG = "UpdateReceiver"
        const val ACTION_STATUS = "com.mateuszbartosik.airplaytv.UPDATE_STATUS"
    }
}
