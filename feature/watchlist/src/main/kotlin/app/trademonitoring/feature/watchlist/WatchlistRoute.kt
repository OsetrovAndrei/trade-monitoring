package app.trademonitoring.feature.watchlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun WatchlistRoute(viewModel: WatchlistViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = viewModel.picker
    var picking by remember { mutableStateOf(false) }
    val defaultName = stringResource(R.string.watchlist_default_name)

    WatchlistScreen(
        state = state,
        canAddSymbol = picker != null,
        onSelectList = viewModel::onSelectList,
        onCreateList = viewModel::onCreateList,
        onDeleteList = viewModel::onDeleteList,
        onAddSymbol = { picking = true },
        onRemoveSymbol = viewModel::onRemoveSymbol,
        onAddToSlot = viewModel::onAddToSlot,
    )
    if (picking && picker != null) {
        picker.Picker(
            current = null,
            onPicked = { symbol ->
                viewModel.onAddSymbol(symbol, defaultName)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}
