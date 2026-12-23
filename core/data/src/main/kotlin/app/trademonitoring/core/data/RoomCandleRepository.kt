package app.trademonitoring.core.data

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.common.AppDispatchers
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.map
import app.trademonitoring.core.database.CandleDao
import app.trademonitoring.core.database.CandleEntity
import app.trademonitoring.core.domain.market.DAY_MS
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.ConnectionState
import app.trademonitoring.core.network.LiveMarket
import app.trademonitoring.core.network.MarketApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

class RoomCandleRepository(
    private val dao: CandleDao,
    private val api: MarketApi,
    private val liveMarket: LiveMarket,
    private val dispatchers: AppDispatchers,
    private val maxCached: Int = CandleRepository.MAX_CACHED,
) : CandleRepository {

    override fun observe(symbol: Symbol, timeframe: Timeframe, limit: Int): Flow<List<Candle>> =
        dao.observeNewest(symbol.value, timeframe.code, limit)
            .map { rows -> rows.asReversed().mapNotNull { it.toContract() } }
            .distinctUntilChanged()
            .flowOn(dispatchers.io)

    override suspend fun refresh(symbol: Symbol, timeframe: Timeframe): Result<Unit> =
        withContext(dispatchers.io) {
            api.candles(symbol, timeframe, limit = pageSize(timeframe)).map { store(it.candles) }
        }

    override suspend fun loadOlder(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?): Result<CandlePage> =
        withContext(dispatchers.io) {
            val before = beforeMs ?: dao.oldestOpenTime(symbol.value, timeframe.code)
            api.candles(symbol, timeframe, beforeMs = before, limit = pageSize(timeframe)).map { page ->
                store(page.candles)
                CandlePage(page.candles, hasMore = page.nextBeforeMs != null)
            }
        }

    override suspend fun applyLive(candle: Candle) = withContext(dispatchers.io) { store(listOf(candle)) }

    override fun live(symbol: Symbol, timeframe: Timeframe): Flow<Candle> =
        liveMarket.candleUpdates(symbol, timeframe).onEach { if (it.closed) applyLive(it) }

    override fun trades(symbol: Symbol): Flow<Tick> = liveMarket.tickUpdates(listOf(symbol))

    override val connected: Flow<Boolean> =
        liveMarket.state.map { it == ConnectionState.CONNECTED }.distinctUntilChanged()

    private suspend fun store(candles: List<Candle>) {
        if (candles.isNotEmpty()) dao.upsertAndPrune(candles.map { it.toEntity() }, maxCached)
    }
}

/**
 * How many candles one request asks for: the server's default page, or more where a day needs more, so the newest page
 * alone carries the 24 h change (1m needs two).
 */
private fun pageSize(timeframe: Timeframe): Int =
    (DAY_MS / timeframe.millis + 2).toInt().coerceIn(ApiPaths.DEFAULT_LIMIT, ApiPaths.MAX_CANDLES_LIMIT)

private fun Candle.toEntity() = CandleEntity(
    symbol = symbol.value,
    timeframe = timeframe.code,
    openTimeMs = openTimeMs,
    open = open,
    high = high,
    low = low,
    close = close,
    volume = volume,
    closed = closed,
)

private fun CandleEntity.toContract(): Candle? {
    val parsed = Symbol.parseOrNull(symbol) ?: return null
    val tf = Timeframe.fromCode(timeframe) ?: return null
    return Candle(parsed, tf, openTimeMs, open, high, low, close, volume, closed)
}
