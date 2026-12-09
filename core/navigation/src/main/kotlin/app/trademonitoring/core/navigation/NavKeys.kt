package app.trademonitoring.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Navigation 3 keys of every MVP screen. Features register the entry for their key through [NavEntryContribution];
 * features never reference each other, they navigate by these keys.
 */
@Serializable
data object WorkspaceKey : NavKey

/**
 * One chart slot in full screen. [symbol] is `EXCHANGE:TICKER` (see `core.model.Symbol`), [timeframe] a
 * `core.model.Timeframe` code, null for the slot's current one.
 */
@Serializable
data class FullscreenChartKey(val symbol: String, val timeframe: String? = null) : NavKey

@Serializable
data object SearchKey : NavKey

@Serializable
data object WatchlistKey : NavKey

@Serializable
data object NewsKey : NavKey

@Serializable
data object SettingsKey : NavKey

/** The list of [DebugDemo] screens. The app shell opens it until a [StartDestination] is bound. */
@Serializable
data object DebugMenuKey : NavKey

@Serializable
data class DebugDemoKey(val id: String) : NavKey
