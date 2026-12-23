package app.trademonitoring.feature.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.trademonitoring.core.navigation.LocalShellChrome
import app.trademonitoring.core.ui.InstrumentPicker
import app.trademonitoring.core.ui.SlotContent

/** The entry of the grid: connects the ViewModel to the stateless [WorkspaceScreen]. */
@Composable
fun WorkspaceRoute(
    slotContent: SlotContent?,
    picker: InstrumentPicker?,
    modifier: Modifier = Modifier,
    viewModel: WorkspaceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.fullscreenSlot != null) { viewModel.onEvent(WorkspaceEvent.CloseFullscreen) }
    val chrome = LocalShellChrome.current
    val fullscreen = state.fullscreenSlot != null
    DisposableEffect(chrome, fullscreen) {
        chrome.setTabsHidden(fullscreen)
        onDispose { chrome.setTabsHidden(false) }
    }
    WorkspaceScreen(state, viewModel::onEvent, slotContent, picker, modifier)
}
