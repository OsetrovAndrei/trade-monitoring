package app.trademonitoring.core.data

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow

/**
 * Candles of one symbol and timeframe: Room keeps the newest ones (so the last data shows offline), the REST history
 * and the live WebSocket candles feed it. A chart reads [observe] for the cached history, [live] for the forming
 * candle and [loadOlder] for the pages further back than the cache.
 */
interface CandleRepository {
    /** The newest [limit] cached candles, oldest first. Emits again whenever the cache changes. */
    fun observe(symbol: Symbol, timeframe: Timeframe, limit: Int = DEFAULT_WINDOW): Flow<List<Candle>>

    /** Fetches the newest page from the server into the cache. */
    suspend fun refresh(symbol: Symbol, timeframe: Timeframe): Result<Unit>

    /**
     * Fetches the page of history that ends before [beforeMs] (scroll-back), by default before the oldest cached
     * candle, and returns it. The page is cached too, but the cache keeps only the newest [MAX_CACHED] candles, so a
     * chart that scrolls further back keeps the returned pages itself. Without any cached candle and no [beforeMs]
     * it loads the newest page instead.
     */
    suspend fun loadOlder(symbol: Symbol, timeframe: Timeframe, beforeMs: Long? = null): Result<CandlePage>

    /** Stores a live candle from the WebSocket (an open candle is overwritten by its later updates). */
    suspend fun applyLive(candle: Candle)

    /**
     * Live updates of one series while collected: the forming candle about once a second, then its closed version.
     * [trades] has the price in between.
     * Closed candles are stored in the cache as they arrive; the forming one is not, so a tick costs no database write.
     * Collect it only while the chart is visible: the WebSocket stays connected while anything collects.
     */
    fun live(symbol: Symbol, timeframe: Timeframe): Flow<Candle>

    /** Every trade of [symbol] while collected, as it happens. Holds the connection as [live] does. */
    fun trades(symbol: Symbol): Flow<Tick>

    /** Whether the live connection is up; collecting it does not open one. */
    val connected: Flow<Boolean>

    companion object {
        const val DEFAULT_WINDOW = 1_000

        /** How many candles per symbol and timeframe stay in the cache. */
        const val MAX_CACHED = 2_000
    }
}

/** One page of history, oldest first. [hasMore] is false at the start of the server's history. */
data class CandlePage(val candles: List<Candle>, val hasMore: Boolean)
