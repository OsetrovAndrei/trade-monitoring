package app.trademonitoring.feature.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.trademonitoring.core.domain.watchlist.Watchlist
import app.trademonitoring.core.domain.watchlist.WatchlistRepository
import app.trademonitoring.core.domain.workspace.WorkspaceRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.network.LiveMarket
import app.trademonitoring.core.network.MarketApi
import app.trademonitoring.core.ui.InstrumentPicker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject

/**
 * Watchlists with prices. Lists and their symbols live in [WatchlistRepository]; prices come from a [QuoteSource]
 * that runs only while the screen is visible and only for the symbols of the selected list.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WatchlistViewModel internal constructor(
    private val repository: WatchlistRepository,
    private val workspaces: WorkspaceRepository,
    private val quotes: QuoteSource,
    /** The instrument search of the app, if `feature:search` is bound; without it "Add" is hidden. */
    val picker: InstrumentPicker?,
) : ViewModel() {
    @Inject
    constructor(
        repository: WatchlistRepository,
        workspaces: WorkspaceRepository,
        api: MarketApi,
        live: LiveMarket,
        picker: Optional<InstrumentPicker>,
    ) : this(repository, workspaces, LiveQuoteSource(RestQuoteSource(api), live), picker.orElse(null))

    private val chosen = MutableStateFlow<Long?>(null)
    private val notice = MutableStateFlow<WatchlistNotice?>(null)

    private data class Selection(val lists: List<Watchlist>, val current: Watchlist?)

    private val selection: Flow<Selection> = combine(repository.watchlists, chosen) { lists, id ->
        Selection(lists, lists.firstOrNull { it.id == id } ?: lists.firstOrNull())
    }

    private val prices: Flow<QuoteBoard> = selection
        .map { it.current?.symbols.orEmpty() }
        .distinctUntilChanged()
        .flatMapLatest { symbols -> quotes.quotes(symbols).onStart { emit(QuoteBoard()) } }

    val state: StateFlow<WatchlistUiState> = combine(selection, prices, notice) { sel, prices, notice ->
        WatchlistUiState(
            lists = sel.lists.map { ListTab(it.id, it.name) },
            selectedId = sel.current?.id,
            rows = sel.current?.symbols.orEmpty().map { QuoteRow(it, prices.quotes[it]) },
            offline = prices.offline,
            loaded = true,
            notice = notice,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WatchlistUiState())

    fun onSelectList(id: Long) {
        chosen.value = id
        notice.value = null
    }

    fun onCreateList(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { chosen.value = repository.createWatchlist(trimmed) }
    }

    fun onDeleteList(id: Long) {
        viewModelScope.launch {
            if (chosen.value == id) chosen.value = null
            repository.deleteWatchlist(id)
        }
    }

    /** Adds [symbol] to the selected list; with no list yet it makes one called [defaultName] first. */
    fun onAddSymbol(symbol: Symbol, defaultName: String) {
        viewModelScope.launch {
            val id = selection.first().current?.id ?: repository.createWatchlist(defaultName).also { chosen.value = it }
            repository.addSymbol(id, symbol)
        }
    }

    fun onRemoveSymbol(symbol: Symbol) {
        viewModelScope.launch {
            val id = selection.first().current?.id ?: return@launch
            repository.removeSymbol(id, symbol)
        }
    }

    /** "Add to slot": writes [symbol] into the active slot of the grid. */
    fun onAddToSlot(symbol: Symbol) {
        viewModelScope.launch {
            val added = workspaces.setActiveSlotSymbol(symbol)
            notice.update { if (added) WatchlistNotice.AddedToSlot(symbol) else WatchlistNotice.NoActiveSlot }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
