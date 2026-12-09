package app.trademonitoring.core.data

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow

/**
 * Candles of one symbol and timeframe: Room is the source the chart reads (so the last data shows offline),
 * the REST history and the live WebSocket candles feed it.
 */
interface CandleRepository {
    /** The newest [limit] cached candles, oldest first. Emits again whenever the cache changes. */
    fun observe(symbol: Symbol, timeframe: Timeframe, limit: Int = DEFAULT_WINDOW): Flow<List<Candle>>

    /** Fetches the newest page from the server into the cache. */
    suspend fun refresh(symbol: Symbol, timeframe: Timeframe): Result<Unit>

    /**
     * Fetches the page before the oldest cached candle (scroll-back). Returns true while the server has more
     * history, false at the start of it. Without any cached candle it loads the newest page instead.
     */
    suspend fun loadOlder(symbol: Symbol, timeframe: Timeframe): Result<Boolean>

    /** Stores a live candle from the WebSocket (an open candle is overwritten by its later updates). */
    suspend fun applyLive(candle: Candle)

    companion object {
        const val DEFAULT_WINDOW = 1_000

        /** How many candles per symbol and timeframe stay in the cache. */
        const val MAX_CACHED = 2_000
    }
}
