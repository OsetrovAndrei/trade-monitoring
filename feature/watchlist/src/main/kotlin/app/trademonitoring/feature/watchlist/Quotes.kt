package app.trademonitoring.feature.watchlist

import androidx.compose.runtime.Immutable
import app.trademonitoring.contract.Candle
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.network.LiveMarket
import app.trademonitoring.core.network.MarketApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.scan

/** The last price of a symbol and its change since the open of the current day, in percent. */
@Immutable
data class Quote(val price: Double, val changePercent: Double, val dayOpen: Double = price / (1 + changePercent / 100.0)) {
    /** The same day with a newer [newPrice]: the open stays, the change follows the price. */
    fun withPrice(newPrice: Double): Quote =
        if (dayOpen == 0.0) copy(price = newPrice) else Quote(newPrice, (newPrice - dayOpen) / dayOpen * 100.0, dayOpen)
}

/** Where the watchlist gets prices. A live source can replace the REST one without touching the screen. */
fun interface QuoteSource {
    /** Emits the quotes known so far, again on every refresh. A symbol with no quote yet is absent from the map. */
    fun quotes(symbols: List<Symbol>): Flow<Map<Symbol, Quote>>
}

/** The quote from the daily candles of a symbol (oldest first): the newest candle's close against its open. */
internal fun quoteFrom(candles: List<Candle>): Quote? {
    val today = candles.lastOrNull() ?: return null
    if (today.open == 0.0) return null
    return Quote(price = today.close, changePercent = (today.close - today.open) / today.open * 100.0, dayOpen = today.open)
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

/**
 * Live prices: the REST quotes give the day's open, and ticks from the WebSocket move the price (and with it the day
 * change) between refreshes. Ticks are sampled every [throttleMs], so a busy symbol redraws the list a few times a second.
 * The connection runs only while this flow is collected (see `LiveMarket`).
 */
class LiveQuoteSource(
    private val base: QuoteSource,
    private val live: LiveMarket,
    private val throttleMs: Long = DEFAULT_THROTTLE_MS,
) : QuoteSource {
    @OptIn(FlowPreview::class)
    override fun quotes(symbols: List<Symbol>): Flow<Map<Symbol, Quote>> {
        if (symbols.isEmpty()) return base.quotes(symbols)
        val prices = live.tickUpdates(symbols)
            .scan(emptyMap<Symbol, Double>()) { acc, tick -> acc + (tick.symbol to tick.price) }
            .sample(throttleMs)
            .onStart { emit(emptyMap()) }
        return combine(base.quotes(symbols), prices) { quotes, ticks ->
            quotes.mapValues { (symbol, quote) -> ticks[symbol]?.let(quote::withPrice) ?: quote }
        }
    }

    companion object {
        const val DEFAULT_THROTTLE_MS = 500L
    }
}
