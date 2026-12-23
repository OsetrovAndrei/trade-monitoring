package app.trademonitoring.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf

/** What a screen may ask of the shell around it. The shell provides it through [LocalShellChrome]. */
fun interface ShellChrome {
    /** Hides the bottom tabs while [hidden]; the screen that hid them must show them again when it leaves. */
    fun setTabsHidden(hidden: Boolean)
}

/** Does nothing outside the shell, so previews and tests need no setup. */
val LocalShellChrome = staticCompositionLocalOf { ShellChrome { } }
