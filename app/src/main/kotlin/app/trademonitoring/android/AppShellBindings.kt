package app.trademonitoring.android

import app.trademonitoring.core.navigation.DebugDemo
import app.trademonitoring.core.navigation.NavEntryContribution
import app.trademonitoring.core.navigation.SelectedTheme
import app.trademonitoring.core.navigation.StartDestination
import app.trademonitoring.core.navigation.ThemeWrapper
import app.trademonitoring.core.navigation.TopLevelDestination
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the shell takes from the Hilt graph; see the binding points in `core:navigation`. */
@Singleton
class AppShellBindings @Inject constructor(
    val entries: Set<@JvmSuppressWildcards NavEntryContribution>,
    val demos: Set<DebugDemo>,
    topLevel: Set<@JvmSuppressWildcards TopLevelDestination>,
    startDestination: Optional<StartDestination>,
    themeWrapper: Optional<ThemeWrapper>,
    selectedTheme: Optional<SelectedTheme>,
) {
    val topLevel: List<TopLevelDestination> = topLevel.sortedBy { it.order }
    val startDestination: StartDestination? = startDestination.orElse(null)
    val themeWrapper: ThemeWrapper? = themeWrapper.orElse(null)
    val selectedTheme: SelectedTheme? = selectedTheme.orElse(null)
}
