package app.trademonitoring.core.data

import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.database.WatchlistDao
import app.trademonitoring.core.database.WatchlistEntity
import app.trademonitoring.core.database.WatchlistItemEntity
import app.trademonitoring.core.database.WatchlistWithItems
import app.trademonitoring.core.domain.watchlist.Watchlist
import app.trademonitoring.core.domain.watchlist.WatchlistRepository
import app.trademonitoring.core.domain.watchlist.movedTo
import app.trademonitoring.core.domain.watchlist.withSymbol
import app.trademonitoring.core.model.Symbol
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomWatchlistRepository(
    private val dao: WatchlistDao,
    private val dispatchers: AppDispatchers,
) : WatchlistRepository {

    override val watchlists: Flow<List<Watchlist>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }.distinctUntilChanged().flowOn(dispatchers.io)

    override suspend fun createWatchlist(name: String): Long =
        withContext(dispatchers.io) { dao.insert(WatchlistEntity(name = name)) }

    override suspend fun renameWatchlist(id: Long, name: String) = withContext(dispatchers.io) { dao.rename(id, name) }

    override suspend fun deleteWatchlist(id: Long) = withContext(dispatchers.io) { dao.delete(id) }

    override suspend fun addSymbol(watchlistId: Long, symbol: Symbol) =
        changeSymbols(watchlistId) { it.withSymbol(symbol) }

    override suspend fun removeSymbol(watchlistId: Long, symbol: Symbol) =
        changeSymbols(watchlistId) { it - symbol }

    override suspend fun moveSymbol(watchlistId: Long, symbol: Symbol, toPosition: Int) =
        changeSymbols(watchlistId) { it.movedTo(symbol, toPosition) }

    private suspend fun changeSymbols(watchlistId: Long, transform: (List<Symbol>) -> List<Symbol>) =
        withContext(dispatchers.io) {
            val current = dao.find(watchlistId)?.toDomain() ?: return@withContext
            val updated = transform(current.symbols)
            if (updated == current.symbols) return@withContext
            dao.replaceItems(
                watchlistId,
                updated.mapIndexed { position, symbol -> WatchlistItemEntity(watchlistId, symbol.value, position) },
            )
        }
}

private fun WatchlistWithItems.toDomain() = Watchlist(
    id = watchlist.id,
    name = watchlist.name,
    symbols = items.sortedBy { it.position }.mapNotNull { Symbol.parseOrNull(it.symbol) },
)
