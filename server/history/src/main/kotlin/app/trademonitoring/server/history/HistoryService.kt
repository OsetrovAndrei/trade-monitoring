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
 * (this service was down), and older ones when a page is short. What market returns is stored, so it is asked once.
 * Holes in the middle of stored data are not detected yet.
 */
class HistoryService(
    private val store: CandleStore,
    private val backfill: BackfillClient,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Series for which market has no older candles (it answered with no candles). */
    private val exhausted = ConcurrentHashMap.newKeySet<String>()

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

    private suspend fun read(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int): List<Candle> =
        withContext(Dispatchers.IO) { store.page(symbol, timeframe, beforeMs, limit) }

    private suspend fun fill(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int) =
        backfill.fetch(symbol, timeframe, fromMs, toMs, limit)?.also { reply ->
            if (reply.candles.isNotEmpty()) withContext(Dispatchers.IO) { store.upsert(reply.candles) }
        }
}
