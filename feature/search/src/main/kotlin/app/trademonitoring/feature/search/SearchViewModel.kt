package app.trademonitoring.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.common.fold
import app.trademonitoring.core.domain.workspace.WorkspaceRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.network.MarketApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Search by ticker and name through the market REST API. Typing is debounced, a newer query cancels the
 * older request at once, and a blank query clears the list at once without a request.
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val api: MarketApi,
    private val workspaces: WorkspaceRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state

    /** Each request has a number, so a retry of the same text is still a new emission. */
    private data class Request(val query: String, val number: Int, val debounce: Boolean)

    private val requests = MutableStateFlow(Request("", 0, debounce = false))

    init {
        viewModelScope.launch {
            // The delay is inside the cancellable block: every new request cancels both the wait and a request in flight.
            requests.collectLatest { request ->
                if (request.debounce) delay(DEBOUNCE_MS)
                search(request.query)
            }
        }
    }

    fun onQueryChanged(text: String) {
        if (text == _state.value.query) return
        val query = text.trim()
        val changed = query != requests.value.query
        _state.update {
            it.copy(
                query = text,
                notice = null,
                status = when {
                    query.isEmpty() -> SearchStatus.Idle
                    changed -> SearchStatus.Loading
                    else -> it.status
                },
                items = if (query.isEmpty()) emptyList() else it.items,
            )
        }
        if (changed) requests.update { Request(query, it.number + 1, debounce = query.isNotEmpty()) }
    }

    fun onRetry() {
        val query = _state.value.query.trim()
        if (query.isEmpty()) return
        _state.update { it.copy(status = SearchStatus.Loading) }
        requests.update { Request(query, it.number + 1, debounce = false) }
    }

    /** Writes [symbol] into the active slot of the active workspace ("Add to slot"). */
    fun onAddToSlot(symbol: Symbol) {
        viewModelScope.launch {
            val added = workspaces.setActiveSlotSymbol(symbol)
            _state.update { it.copy(notice = if (added) SearchNotice.AddedToSlot(symbol) else SearchNotice.NoActiveSlot) }
        }
    }

    private suspend fun search(query: String) {
        if (query.isEmpty()) return
        api.searchInstruments(query, limit = LIMIT).fold(
            onSuccess = { response ->
                val items = response.items.map { it.toItem() }
                _state.update {
                    it.copy(items = items, status = if (items.isEmpty()) SearchStatus.Empty else SearchStatus.Results)
                }
            },
            onFailure = { _state.update { it.copy(items = emptyList(), status = SearchStatus.Error) } },
        )
    }

    private companion object {
        const val DEBOUNCE_MS = 300L
        const val LIMIT = 30
    }
}
