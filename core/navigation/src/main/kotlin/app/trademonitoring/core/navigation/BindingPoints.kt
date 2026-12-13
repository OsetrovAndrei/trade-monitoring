package app.trademonitoring.core.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.flow.Flow

/**
 * The app shell's binding points. A module contributes through Hilt from its own module and `app` is never edited:
 *
 * - [NavEntryContribution], [DebugDemo] and [TopLevelDestination]: `@Provides @IntoSet` (collections, may be empty).
 * - [StartDestination], [ThemeWrapper] and [SelectedTheme]: `@Binds` or `@Provides` of a single value;
 *   they are optional (`@BindsOptionalOf`) and the shell has defaults.
 *
 * All of them are declared in [NavigationBindingsModule], so the Hilt graph compiles before anything is bound.
 */
fun interface NavEntryContribution {
    /** Adds the entries of this module, e.g. `scope.entry<SearchKey> { SearchRoute() }`. */
    fun install(scope: EntryProviderScope<NavKey>)
}

/** A screen of the debug menu (component gallery, chart spike, ...). [id] is unique; the title is a string resource. */
class DebugDemo(
    val id: String,
    @StringRes val titleRes: Int,
    val content: @Composable () -> Unit,
)

/** The first screen of the app. Until it is bound (stream 2.2) the shell opens [DebugMenuKey]. */
class StartDestination(val key: NavKey)

/** Wraps the whole UI in the selected theme (the Aurora theme from `core:designsystem` binds it). */
fun interface ThemeWrapper {
    @Composable
    fun Wrap(themeId: String, content: @Composable () -> Unit)
}

/** The id of the theme the user selected (the settings store binds it). */
fun interface SelectedTheme {
    fun themeId(): Flow<String>
}

const val DEFAULT_THEME_ID = "aurora"

/**
 * A tab of the shell's bottom bar. Each feature contributes its own; the shell sorts them by [order] and shows the bar
 * while a top-level screen is open. Opening a tab replaces the back stack, so back from a tab leaves the app.
 */
class TopLevelDestination(
    val key: NavKey,
    /** Position in the bar, left to right. */
    val order: Int,
    @StringRes val labelRes: Int,
    val icon: @Composable () -> Unit,
)
