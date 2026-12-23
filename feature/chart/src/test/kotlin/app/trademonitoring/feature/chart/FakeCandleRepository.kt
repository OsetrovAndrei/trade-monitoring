package app.trademonitoring.feature.chart

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.data.CandlePage
import app.trademonitoring.core.data.CandleRepository
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onSubscription

/** [CandleRepository] for slot tests: the test sets the cache, the pages and the refresh result, and pushes live candles
 * and trades. */
class FakeCandleRepository : CandleRepository {
    val cache = MutableStateFlow<List<Candle>>(emptyList())
    var refreshResult: Result<Unit> = Result.Success(Unit)

    /** What [refresh] puts into the cache when it succeeds. */
    var serverPage: List<Candle> = emptyList()

    /** Pages handed out by [loadOlder], first in, first out. */
    val olderPages = ArrayDeque<Result<CandlePage>>()

    val refreshCalls = mutableListOf<Pair<Symbol, Timeframe>>()
    val olderRequests = mutableListOf<Long?>()
    var liveCollectors = 0
        private set

    private val live = MutableSharedFlow<Candle>(extraBufferCapacity = 64)

    /** How many [observe] collections fail at once, as a database error would. */
    var observeFailures = 0
    var observeCalls = 0
        private set

    override fun observe(symbol: Symbol, timeframe: Timeframe, limit: Int): Flow<List<Candle>> = flow {
        observeCalls++
        if (observeFailures > 0) {
            observeFailures--
            throw java.io.IOException("database is locked")
        }
        emitAll(cache.map { list -> list.filter { it.symbol == symbol && it.timeframe == timeframe }.sortedBy { it.openTimeMs }.takeLast(limit) })
    }

    override suspend fun refresh(symbol: Symbol, timeframe: Timeframe): Result<Unit> {
        refreshCalls += symbol to timeframe
        if (refreshResult is Result.Success) cache.value = (cache.value + serverPage).distinctBy { it.symbol to it.timeframe to it.openTimeMs }
        return refreshResult
    }

    override suspend fun loadOlder(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?): Result<CandlePage> {
        olderRequests += beforeMs
        return olderPages.removeFirstOrNull() ?: Result.Success(CandlePage(emptyList(), hasMore = false))
    }

    override suspend fun applyLive(candle: Candle) {
        cache.value = cache.value.filterNot { it.symbol == candle.symbol && it.timeframe == candle.timeframe && it.openTimeMs == candle.openTimeMs } + candle
    }

    override fun live(symbol: Symbol, timeframe: Timeframe): Flow<Candle> = live
        .onSubscription { liveCollectors++ }
        .onCompletion { liveCollectors-- }
        .filter { it.symbol == symbol && it.timeframe == timeframe }

    private val trades = MutableSharedFlow<Tick>(extraBufferCapacity = 64)

    override val connected = MutableStateFlow(true)

    override fun trades(symbol: Symbol): Flow<Tick> = trades.filter { it.symbol == symbol }

    fun sendTrade(trade: Tick) {
        check(trades.tryEmit(trade)) { "trade buffer full" }
    }

    fun sendLive(candle: Candle) {
        check(live.tryEmit(candle)) { "live buffer full" }
    }
}
