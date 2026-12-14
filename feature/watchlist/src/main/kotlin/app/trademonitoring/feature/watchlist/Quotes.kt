package app.trademonitoring.feature.watchlist

import androidx.compose.runtime.Immutable
import app.trademonitoring.contract.Candle
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.MarketApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The last price of a symbol and its change since the open of the current day, in percent. */
@Immutable
data class Quote(val price: Double, val changePercent: Double)

/** Where the watchlist gets prices. A live source can replace the REST one without touching the screen. */
fun interface QuoteSource {
    /** Emits the quotes known so far, again on every refresh. A symbol with no quote yet is absent from the map. */
    fun quotes(symbols: List<Symbol>): Flow<Map<Symbol, Quote>>
}

/** The quote from the daily candles of a symbol (oldest first): the newest candle's close against its open. */
internal fun quoteFrom(candles: List<Candle>): Quote? {
    val today = candles.lastOrNull() ?: return null
    if (today.open == 0.0) return null
    return Quote(price = today.close, changePercent = (today.close - today.open) / today.open * 100.0)
}

/**
 * Polls the newest daily candle of every symbol through REST. A failed symbol keeps its previous quote,
 * so one flaky request never blanks the list.
 */
class RestQuoteSource(
    private val api: MarketApi,
    private val refreshMs: Long = DEFAULT_REFRESH_MS,
) : QuoteSource {
    override fun quotes(symbols: List<Symbol>): Flow<Map<Symbol, Quote>> = flow {
        if (symbols.isEmpty()) {
            emit(emptyMap())
            return@flow
        }
        var known = emptyMap<Symbol, Quote>()
        while (true) {
            val fresh = coroutineScope {
                symbols.map { symbol -> async { symbol to fetch(symbol) } }.awaitAll()
            }
            known = known + fresh.mapNotNull { (symbol, quote) -> quote?.let { symbol to it } }
            emit(known)
            delay(refreshMs)
        }
    }

    private suspend fun fetch(symbol: Symbol): Quote? =
        api.candles(symbol, Timeframe.D1, limit = 1).getOrNull()?.let { quoteFrom(it.candles) }

    companion object {
        const val DEFAULT_REFRESH_MS = 15_000L
    }
}
