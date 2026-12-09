package app.trademonitoring.core.domain.watchlist

import app.trademonitoring.core.model.Symbol
import kotlinx.coroutines.flow.Flow

/** A named, ordered list of symbols. A symbol appears at most once per list. */
data class Watchlist(
    val id: Long,
    val name: String,
    val symbols: List<Symbol>,
)

/** Watchlists, cached in Room (`core:data`). Prices and day change come from the live feed, not from here. */
interface WatchlistRepository {
    val watchlists: Flow<List<Watchlist>>

    suspend fun createWatchlist(name: String): Long

    suspend fun renameWatchlist(id: Long, name: String)

    suspend fun deleteWatchlist(id: Long)

    /** Appends [symbol] to the end; does nothing if it is already in the list. */
    suspend fun addSymbol(watchlistId: Long, symbol: Symbol)

    suspend fun removeSymbol(watchlistId: Long, symbol: Symbol)

    /** Moves the symbol to [toPosition] (clamped to the list). Does nothing if it is not in the list. */
    suspend fun moveSymbol(watchlistId: Long, symbol: Symbol, toPosition: Int)
}

/** Pure list helpers, shared by the Room implementation and the fake so both behave the same. */
fun List<Symbol>.withSymbol(symbol: Symbol): List<Symbol> = if (symbol in this) this else this + symbol

fun List<Symbol>.movedTo(symbol: Symbol, toPosition: Int): List<Symbol> {
    if (symbol !in this) return this
    val rest = this - symbol
    return rest.toMutableList().apply { add(toPosition.coerceIn(0, rest.size), symbol) }
}
