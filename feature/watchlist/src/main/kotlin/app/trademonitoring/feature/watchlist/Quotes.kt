package app.trademonitoring.feature.watchlist

import androidx.compose.runtime.Immutable
import app.trademonitoring.contract.Candle
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.domain.market.dayReferenceIndex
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

/**
 * The last price of a symbol and its change over 24 hours in percent, against [reference] (the price 24 hours back by
 * `dayChangePercent`, the rule the chart uses too). Both are null while the history does not reach back that far.
 */
@Immutable
data class Quote(
    val price: Double,
    val changePercent: Double?,
    val reference: Double? = changePercent?.let { price / (1 + it / 100.0) },
) {
    /** A newer [newPrice] against the same reference: the change follows the price. */
    fun withPrice(newPrice: Double): Quote =
        if (reference == null || reference == 0.0) copy(price = newPrice)
        else Quote(newPrice, (newPrice - reference) / reference * 100.0, reference)
}

/** The quotes known so far; [offline] when the server answered none of the last refresh's requests. */
@Immutable
data class QuoteBoard(val quotes: Map<Symbol, Quote> = emptyMap(), val offline: Boolean = false)

/** Where the watchlist gets prices. A live source can replace the REST one without touching the screen. */
fun interface QuoteSource {
    /** Emits the board again on every refresh. A symbol with no quote yet is absent from it. */
    fun quotes(symbols: List<Symbol>): Flow<QuoteBoard>
}

/**
 * The quote from the hourly candles of a symbol (oldest first, [QUOTE_CANDLES] of them): the newest close against the
 * reference close of [dayReferenceIndex]. Without one (a history shorter than a day, or a hole) there is no change,
 * as on the chart.
 *
 * The REST history holds closed candles only, while the chart also has the forming one from the socket. After a closed
 * candle the reference is therefore counted from the next hour, the one the live price belongs to.
 */
internal fun quoteFrom(candles: List<Candle>): Quote? {
    val last = candles.lastOrNull() ?: return null
    val formingHour = if (last.closed) 1 else 0
    val index = dayReferenceIndex(candles.size + formingHour, QUOTE_TIMEFRAME.millis) {
        if (it < candles.size) candles[it].openTimeMs else last.openTimeMs + QUOTE_TIMEFRAME.millis
    }
    val reference = if (index >= 0) candles[index].close.takeIf { it != 0.0 } else null
    val change = reference?.let { (last.close - it) / it * 100.0 }
    return Quote(price = last.close, changePercent = change, reference = reference)
}

/** The quote reads hourly candles: 24 back plus the forming one. */
internal val QUOTE_TIMEFRAME = Timeframe.H1
internal const val QUOTE_CANDLES = 25

/**
 * Polls the last day of hourly candles of every symbol through REST. A failed symbol keeps its previous quote,
 * so one flaky request never blanks the list.
 */
class RestQuoteSource(
    private val api: MarketApi,
    private val refreshMs: Long = DEFAULT_REFRESH_MS,
) : QuoteSource {
    override fun quotes(symbols: List<Symbol>): Flow<QuoteBoard> = flow {
        if (symbols.isEmpty()) {
            emit(QuoteBoard())
            return@flow
        }
        var known = emptyMap<Symbol, Quote>()
        while (true) {
            val fresh = coroutineScope {
                symbols.map { symbol -> async { symbol to fetch(symbol) } }.awaitAll()
            }
            known = known + fresh.mapNotNull { (symbol, result) -> result.getOrNull()?.let { symbol to it } }
            emit(QuoteBoard(known, offline = fresh.all { (_, result) -> result is Result.Failure }))
            delay(refreshMs)
        }
    }

    /** The quote of [symbol] (null while the server has no candles of it), or the failure of the request. */
    private suspend fun fetch(symbol: Symbol): Result<Quote?> {
        val response = api.candles(symbol, QUOTE_TIMEFRAME, limit = QUOTE_CANDLES)
        if (response is Result.Failure) return response
        val hourly = response.getOrNull()?.candles.orEmpty()
        if (hourly.isNotEmpty()) return Result.Success(quoteFrom(hourly))
        // No hour has closed yet for a symbol the server has only just started to record: show the last minute's price.
        val minute = api.candles(symbol, Timeframe.M1, limit = 1).getOrNull()?.candles?.lastOrNull()
        return Result.Success(minute?.let { Quote(price = it.close, changePercent = null) })
    }

    companion object {
        const val DEFAULT_REFRESH_MS = 15_000L
    }
}

/**
 * Live prices: the REST quotes give the reference price, and ticks from the WebSocket move the price (and with it the
 * 24 h change) between refreshes. Ticks are sampled every [throttleMs], so a busy symbol redraws the list a few times a second.
 * The connection runs only while this flow is collected (see `LiveMarket`).
 */
class LiveQuoteSource(
    private val base: QuoteSource,
    private val live: LiveMarket,
    private val throttleMs: Long = DEFAULT_THROTTLE_MS,
) : QuoteSource {
    @OptIn(FlowPreview::class)
    override fun quotes(symbols: List<Symbol>): Flow<QuoteBoard> {
        if (symbols.isEmpty()) return base.quotes(symbols)
        val prices = live.tickUpdates(symbols)
            .scan(emptyMap<Symbol, Double>()) { acc, tick -> acc + (tick.symbol to tick.price) }
            .sample(throttleMs)
            .onStart { emit(emptyMap()) }
        return combine(base.quotes(symbols), prices) { board, ticks ->
            val quotes = board.quotes
            val moved = quotes.mapValues { (symbol, quote) -> ticks[symbol]?.let(quote::withPrice) ?: quote }
            // A traded symbol without history yet has a price already.
            val added = ticks.filterKeys { it !in quotes }.mapValues { (_, price) -> Quote(price, changePercent = null) }
            board.copy(quotes = moved + added)
        }
    }

    companion object {
        const val DEFAULT_THROTTLE_MS = 500L
    }
}
