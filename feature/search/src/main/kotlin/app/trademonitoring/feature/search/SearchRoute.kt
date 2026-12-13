package app.trademonitoring.feature.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.trademonitoring.core.designsystem.components.TmTopBar
import app.trademonitoring.core.designsystem.theme.TmSize
import app.trademonitoring.core.designsystem.theme.TmTheme
import app.trademonitoring.core.model.Symbol

/** The search screen: a tap on a result writes the instrument into the active slot of the grid. */
@Composable
fun SearchRoute(viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SearchScreen(
        state = state,
        onQueryChange = viewModel::onQueryChanged,
        onAddToSlot = viewModel::onAddToSlot,
        onRetry = viewModel::onRetry,
    )
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onAddToSlot: (Symbol) -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TmTopBar(stringResource(R.string.search_title))
        Text(
            stringResource(R.string.search_add_hint),
            Modifier.padding(horizontal = TmSize.screenPadding),
            style = TmTheme.typography.caption,
            color = TmTheme.colors.text.secondary,
        )
        SearchPanel(
            state = state,
            onQueryChange = onQueryChange,
            onPick = onAddToSlot,
            onRetry = onRetry,
            modifier = Modifier.padding(TmSize.screenPadding),
        )
    }
}
