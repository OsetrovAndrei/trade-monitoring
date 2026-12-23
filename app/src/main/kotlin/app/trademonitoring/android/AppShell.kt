package app.trademonitoring.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.trademonitoring.core.designsystem.components.TmBottomBar
import app.trademonitoring.core.designsystem.components.TmNavItem
import app.trademonitoring.core.navigation.DEFAULT_THEME_ID
import app.trademonitoring.core.navigation.DebugDemoKey
import app.trademonitoring.core.navigation.DebugMenuKey
import app.trademonitoring.core.navigation.LocalNavigator
import app.trademonitoring.core.navigation.LocalShellChrome
import app.trademonitoring.core.navigation.Navigator
import app.trademonitoring.core.navigation.ShellChrome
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
    val tabs = bindings.topLevel
    val navigator = remember(backStack, tabs) {
        object : Navigator {
            override fun navigateTo(key: NavKey) {
                if (tabs.any { it.key == key }) {
                    backStack.clear()
                    backStack.add(key)
                } else {
                    backStack.add(key)
                }
            }

            override fun back() {
                backStack.removeLastOrNull()
            }
        }
    }
    val current = backStack.lastOrNull()
    var tabsHidden by remember { mutableStateOf(false) }
    val chrome = remember { ShellChrome { tabsHidden = it } }
    // In landscape the system navigation bar and the cutout are on the sides; no screen may go under them.
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        CompositionLocalProvider(LocalNavigator provides navigator, LocalShellChrome provides chrome) {
            NavDisplay(
                modifier = Modifier.weight(1f),
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = entryProvider<NavKey> {
                    entry<DebugMenuKey> {
                        DebugMenuScreen(demos = bindings.demos.sortedBy { it.id }, onOpen = { backStack.add(DebugDemoKey(it.id)) })
                    }
                    entry<DebugDemoKey> { key ->
                        DebugDemoScreen(demo = demosById[key.id], onBack = { backStack.removeLastOrNull() })
                    }
                    bindings.entries.forEach { it.install(this) }
                },
            )
        }
        // The bar shows on the screens that are tabs; opening a tab replaces the back stack.
        if (!tabsHidden && tabs.size > 1 && tabs.any { it.key == current }) {
            TmBottomBar(
                tabs.map { tab ->
                    TmNavItem(
                        label = stringResource(tab.labelRes),
                        selected = tab.key == current,
                        onClick = { navigator.navigateTo(tab.key) },
                        icon = tab.icon,
                    )
                },
            )
        }
    }
}
