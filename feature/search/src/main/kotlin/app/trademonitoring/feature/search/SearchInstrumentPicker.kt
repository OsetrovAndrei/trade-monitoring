package app.trademonitoring.feature.search

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.trademonitoring.core.designsystem.components.TmBottomSheet
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.ui.InstrumentPicker
import javax.inject.Inject

/** The [InstrumentPicker] of the app: a bottom sheet with the search panel. `feature:workspace` shows it for a slot. */
class SearchInstrumentPicker @Inject constructor() : InstrumentPicker {
    @Composable
    override fun Picker(current: Symbol?, onPicked: (Symbol) -> Unit, onDismiss: () -> Unit) {
        // One ViewModel for all openings (a store cannot drop a key); it is cleared when the sheet leaves
        // the composition, so every opening starts empty and rotation keeps the query.
        val viewModel: SearchViewModel = hiltViewModel(key = "instrument-picker")
        DisposableEffect(viewModel) { onDispose { viewModel.onQueryChanged("") } }
        val state by viewModel.state.collectAsStateWithLifecycle()
        TmBottomSheet(onDismiss = onDismiss) {
            SearchPanel(
                state = state,
                onQueryChange = viewModel::onQueryChanged,
                onPick = onPicked,
                onRetry = viewModel::onRetry,
                modifier = Modifier.navigationBarsPadding().padding(horizontal = TmSize.screenPadding),
            )
        }
    }
}
