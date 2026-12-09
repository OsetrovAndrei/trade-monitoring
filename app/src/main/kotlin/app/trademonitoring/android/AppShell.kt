package app.trademonitoring.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.trademonitoring.core.navigation.DEFAULT_THEME_ID
import app.trademonitoring.core.navigation.DebugDemoKey
import app.trademonitoring.core.navigation.DebugMenuKey
import kotlinx.coroutines.flow.flowOf

/**
 * The app shell: theme, Navigation 3 and the entries that modules contribute through Hilt.
 * Without a bound start destination it opens the debug menu.
 */
@Composable
fun AppShell(bindings: AppShellBindings) {
    val themeIds = remember(bindings) { bindings.selectedTheme?.themeId() ?: flowOf(DEFAULT_THEME_ID) }
    val themeId by themeIds.collectAsStateWithLifecycle(initialValue = DEFAULT_THEME_ID)
    val wrap = bindings.themeWrapper
    val content: @Composable () -> Unit = { Navigation(bindings) }
    if (wrap != null) {
        wrap.Wrap(themeId, content)
    } else {
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(modifier = Modifier.fillMaxSize(), content = content)
        }
    }
}

@Composable
private fun Navigation(bindings: AppShellBindings) {
    val backStack = rememberNavBackStack(bindings.startDestination?.key ?: DebugMenuKey)
    val demosById = remember(bindings) { bindings.demos.associateBy { it.id } }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider<NavKey> {
            entry<DebugMenuKey> {
                DebugMenuScreen(demos = bindings.demos.sortedBy { it.title }, onOpen = { backStack.add(DebugDemoKey(it.id)) })
            }
            entry<DebugDemoKey> { key ->
                DebugDemoScreen(demo = demosById[key.id], onBack = { backStack.removeLastOrNull() })
            }
            bindings.entries.forEach { it.install(this) }
        },
    )
}
