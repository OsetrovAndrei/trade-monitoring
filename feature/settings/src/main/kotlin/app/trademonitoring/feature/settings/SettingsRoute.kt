package app.trademonitoring.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // What the screen is actually shown in: the chosen per-app language, or the system one until the user chooses.
    val language = AppLanguage.of(LocalConfiguration.current.locales[0]?.language)

    SettingsScreen(state = state, language = language, onLanguage = ::applyLanguage, onEvent = viewModel::onEvent)
}
