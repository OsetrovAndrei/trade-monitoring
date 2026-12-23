package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.CandlesNotSupportedException
import app.trademonitoring.server.exchange.ExchangeAdapter
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("CandleSources")

/**
 * The venue's own version of [candle], which was built from only a part of its trades. A venue without candle history
 * has nothing better, so [candle] stays; null (the venue does not have it yet, or did not answer) leaves a hole that
 * history fills later.
 */
suspend fun venueCandle(adapter: ExchangeAdapter?, candle: Candle, throttle: Throttle? = null): Candle? {
    if (adapter == null || !adapter.hasHistory) return candle
    val from = candle.openTimeMs
    return try {
        throttle?.await()
        adapter.candles(candle.symbol.ticker, candle.timeframe, from, from + candle.timeframe.millis, 1)
            .firstOrNull { it.openTimeMs == from }
    } catch (e: CandlesNotSupportedException) {
        candle
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("{} {}: partial candle dropped, the exchange did not answer: {}", candle.symbol, candle.timeframe.code, e.message)
        null
    }
}

/**
 * Closed candles from the start of the day to [nowMs], to complete the forming candles of a stream that just started:
 * 15-minute ones up to the current quarter of an hour and 1-minute ones after it. Empty when the venue has no history.
 */
suspend fun earlierCandles(adapter: ExchangeAdapter, symbol: Symbol, nowMs: Long, throttle: Throttle? = null): List<Candle> {
    if (!adapter.hasHistory) return emptyList()
    val day = Timeframe.D1.bucketStart(nowMs)
    val quarter = Timeframe.M15.bucketStart(nowMs)
    return try {
        val quarters = if (quarter > day) {
            throttle?.await()
            adapter.candles(symbol.ticker, Timeframe.M15, day, quarter, ((quarter - day) / Timeframe.M15.millis).toInt())
        } else {
            emptyList()
        }
        throttle?.await()
        val minutes = adapter.candles(symbol.ticker, Timeframe.M1, quarter, null, (Timeframe.M15.seconds / 60).toInt())
        quarters + minutes
    } catch (e: CandlesNotSupportedException) {
        emptyList()
    }
}
