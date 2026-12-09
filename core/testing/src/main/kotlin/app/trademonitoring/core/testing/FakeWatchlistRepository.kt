package app.trademonitoring.core.testing

import app.trademonitoring.core.domain.watchlist.Watchlist
import app.trademonitoring.core.domain.watchlist.WatchlistRepository
import app.trademonitoring.core.domain.watchlist.movedTo
import app.trademonitoring.core.domain.watchlist.withSymbol
import app.trademonitoring.core.model.Symbol
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeWatchlistRepository(initial: List<Watchlist> = emptyList()) : WatchlistRepository {
    private val all = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    override val watchlists: Flow<List<Watchlist>> = all

    override suspend fun createWatchlist(name: String): Long {
        val id = nextId++
        all.update { it + Watchlist(id, name, emptyList()) }
        return id
    }

    override suspend fun renameWatchlist(id: Long, name: String) = change(id) { it.copy(name = name) }

    override suspend fun deleteWatchlist(id: Long) = all.update { list -> list.filterNot { it.id == id } }

    override suspend fun addSymbol(watchlistId: Long, symbol: Symbol) =
        change(watchlistId) { it.copy(symbols = it.symbols.withSymbol(symbol)) }

    override suspend fun removeSymbol(watchlistId: Long, symbol: Symbol) =
        change(watchlistId) { it.copy(symbols = it.symbols - symbol) }

    override suspend fun moveSymbol(watchlistId: Long, symbol: Symbol, toPosition: Int) =
        change(watchlistId) { it.copy(symbols = it.symbols.movedTo(symbol, toPosition)) }

    private fun change(id: Long, transform: (Watchlist) -> Watchlist) =
        all.update { list -> list.map { if (it.id == id) transform(it) else it } }
}
