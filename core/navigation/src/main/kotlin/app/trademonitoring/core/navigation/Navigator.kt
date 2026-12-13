package app.trademonitoring.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey

/**
 * How a screen moves to another one without knowing the back stack. The shell provides the real one through
 * [LocalNavigator]; features navigate by the keys in `NavKeys.kt` and never reference each other.
 */
interface Navigator {
    /** Opens [key]. A top-level destination (see [TopLevelDestination]) replaces the back stack, any other key is pushed. */
    fun navigateTo(key: NavKey)

    /** Goes back one screen. */
    fun back()
}

/** Does nothing: the default outside the shell, so previews and tests need no setup. */
object NoOpNavigator : Navigator {
    override fun navigateTo(key: NavKey) = Unit
    override fun back() = Unit
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { NoOpNavigator }
