package app.trademonitoring.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** AppCompatActivity, not ComponentActivity: per-app languages below Android 13 go through AppCompat. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject
    lateinit var shell: AppShellBindings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        defaultToRussian()
        enableEdgeToEdge()
        setContent { AppShell(shell) }
    }

    /**
     * The interface starts in Russian whatever the system language is, until a language is chosen in the settings.
     * Runs after `super.onCreate`, where the stored choice is already loaded; on the first launch it recreates
     * the activity once.
     */
    private fun defaultToRussian() {
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ru"))
        }
    }
}
