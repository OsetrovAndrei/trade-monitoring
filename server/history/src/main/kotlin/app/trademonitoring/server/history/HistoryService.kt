package app.trademonitoring.server.history

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.CandleHistoryResponse
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves candle pages from the store and asks market for what is missing: the newest candles when the store lags behind
 * (this service was down), holes inside a page (the recorder was down while this service was not, or both came back and
 * recorded new candles first), and older ones when a page is short. What market returns is stored, so it is asked once;
 * a hole market cannot fill (a market that was closed) is remembered and not asked again.
 */
class HistoryService(
    private val store: CandleStore,
    private val backfill: BackfillClient,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Series for which market has no older candles (it answered with no candles). */
    private val exhausted = ConcurrentHashMap.newKeySet<String>()

    /** Holes market could not fill, as "series/fromMs/toMs". */
    private val knownHoles = ConcurrentHashMap.newKeySet<String>()

    suspend fun page(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int): CandleHistoryResponse {
        val size = limit.coerceIn(1, ApiPaths.MAX_CANDLES_LIMIT)
        val key = "${symbol.value}/${timeframe.code}"
        var candles = read(symbol, timeframe, beforeMs, size)

        if (beforeMs == null && candles.isNotEmpty()) {
            val lastClosedOpen = timeframe.bucketStart(clock()) - timeframe.millis
            val newest = candles.last().openTimeMs
            if (newest < lastClosedOpen) {
                fill(symbol, timeframe, fromMs = newest + timeframe.millis, toMs = null, limit = size)
                candles = read(symbol, timeframe, null, size)
            }
        }

        candles = fillHoles(symbol, timeframe, key, beforeMs, size, candles)

        var failed = false
        if (candles.size < size && key !in exhausted) {
            val missing = size - candles.size
            val reply = fill(symbol, timeframe, fromMs = null, toMs = candles.firstOrNull()?.openTimeMs ?: beforeMs, limit = missing)
            when {
                reply == null || reply.error != null -> failed = true
                // Only an empty answer proves the end: market drops the still-forming candle, so a short one is not final.
                reply.candles.isEmpty() -> exhausted += key
            }
            candles = read(symbol, timeframe, beforeMs, size)
        }

        val more = candles.isNotEmpty() && (candles.size >= size || failed || key !in exhausted)
        return CandleHistoryResponse(candles, if (more) candles.first().openTimeMs else null)
    }

    /**
     * Fills the holes of [candles], newest first and at most [MAX_HOLES_PER_PAGE] of them, each with at most [size]
     * candles (its newest part: the rest of a long hole is found again by the next page).
     */
    private suspend fun fillHoles(
        symbol: Symbol,
        timeframe: Timeframe,
        key: String,
        beforeMs: Long?,
        size: Int,
        candles: List<Candle>,
    ): List<Candle> {
        var page = candles
        repeat(MAX_HOLES_PER_PAGE) {
            val hole = newestHole(page, timeframe.millis) { from, to -> "$key/$from/$to" !in knownHoles } ?: return page
            val (from, to) = hole
            val wanted = ((to - from) / timeframe.millis).toInt().coerceAtMost(size)
            val reply = fill(symbol, timeframe, fromMs = from, toMs = to, limit = wanted)
            if (reply == null || reply.error != null) return page // market is away: serve what is stored, ask next time
            if (reply.candles.size < wanted) knownHoles += "$key/$from/$to"
            page = read(symbol, timeframe, beforeMs, size)
        }
        return page
    }

    private suspend fun read(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int): List<Candle> =
        withContext(Dispatchers.IO) { store.page(symbol, timeframe, beforeMs, limit) }

    private suspend fun fill(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int) =
        backfill.fetch(symbol, timeframe, fromMs, toMs, limit)?.also { reply ->
            if (reply.candles.isNotEmpty()) withContext(Dispatchers.IO) { store.upsert(reply.candles) }
        }

    private companion object {
        /** Each hole costs one market request; a page asks for a few at most and the next page goes on. */
        const val MAX_HOLES_PER_PAGE = 3
    }
}

/**
 * The newest gap between two neighbours of [candles] (oldest first) that [wanted] accepts, as the open time of the first
 * missing candle and the open time of the candle after the gap; null when there is none.
 */
internal fun newestHole(candles: List<Candle>, intervalMs: Long, wanted: (Long, Long) -> Boolean): Pair<Long, Long>? {
    for (i in candles.lastIndex downTo 1) {
        val from = candles[i - 1].openTimeMs + intervalMs
        val to = candles[i].openTimeMs
        if (to > from && wanted(from, to)) return from to to
    }
    return null
}
