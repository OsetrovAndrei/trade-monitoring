package app.trademonitoring.feature.watchlist

import androidx.compose.runtime.Immutable
import app.trademonitoring.core.model.Symbol

@Immutable
data class WatchlistUiState(
    /** Every list, in the order the user made them. */
    val lists: List<ListTab> = emptyList(),
    /** The list on screen, or null when there is none yet. */
    val selectedId: Long? = null,
    val rows: List<QuoteRow> = emptyList(),
    /** False until the lists are read from the database, so the empty state does not flash. */
    val loaded: Boolean = false,
    /** The server does not answer: prices are missing or old. */
    val offline: Boolean = false,
    val notice: WatchlistNotice? = null,
)

@Immutable
data class ListTab(val id: Long, val name: String)

/** One symbol of the selected list. [quote] is null until the first price arrives. */
@Immutable
data class QuoteRow(val symbol: Symbol, val quote: Quote?)

sealed interface WatchlistNotice {
    data class AddedToSlot(val symbol: Symbol) : WatchlistNotice

    data object NoActiveSlot : WatchlistNotice
}
