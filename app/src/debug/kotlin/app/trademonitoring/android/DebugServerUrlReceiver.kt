package app.trademonitoring.android

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.trademonitoring.core.domain.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Debug builds only: stores the server address the app talks to, so a tablet can point at the dev server
 * without a rebuild and without a settings screen (there is none yet).
 *
 * ```
 * adb shell am broadcast -n app.trademonitoring/app.trademonitoring.android.DebugServerUrlReceiver --es url http://192.168.1.3:8080
 * ```
 *
 * With the tablet on USB, `adb reverse tcp:8080 tcp:8080` and `--es url http://localhost:8080` work too.
 * The value goes through the same validation as the settings repository; the app picks it up live.
 */
@AndroidEntryPoint
class DebugServerUrlReceiver : BroadcastReceiver() {
    @Inject
    lateinit var settings: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val url = intent.getStringExtra(EXTRA_URL) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val saved = settings.setServerUrl(url)
                Log.i(TAG, if (saved) "Server address set to $url" else "Rejected server address: $url")
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val EXTRA_URL = "url"
        const val TAG = "DebugServerUrl"
    }
}
