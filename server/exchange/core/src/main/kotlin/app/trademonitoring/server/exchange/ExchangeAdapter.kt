package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow

/**
 * One exchange's adapter: turns its public trade stream into shared [Tick]s.
 * The stream never ends by itself: on a drop the adapter reconnects after a delay ([Backoff]).
 * It stops only when the coroutine collecting it is cancelled.
 */
interface ExchangeAdapter {
    /** Exchange code in upper case, as in [app.trademonitoring.core.model.Symbol]: `BINANCE`, `BYBIT`. */
    val exchange: String

    /** State of the adapter's connections, for `/status/exchanges` and logs. */
    val status: StreamStatusRegistry

    /**
     * Whether [trades] may be collected several times at once, so that the market service can stream a ticker
     * when a client asks for it. False when the venue allows one connection only.
     */
    val onDemand: Boolean get() = true

    /** False when [candles] never returns anything, so trades are the only source of candles. */
    val hasHistory: Boolean get() = true

    /** Trades for exchange tickers (`BTCUSDT`). Tickers are passed in the form the exchange expects. */
    fun trades(tickers: Collection<String>): Flow<Tick>

    /**
     * Closed candles over REST, for backfilling history. Optional: the default says the exchange cannot do it.
     * Returns only closed candles, oldest first, with `openTimeMs` in `[fromMs, toMs)` when the bounds are set,
     * at most [limit] of them (the newest ones when the range holds more).
     * Implementations that support it throw other exceptions for network errors, as usual.
     */
    suspend fun candles(ticker: String, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): List<Candle> =
        throw CandlesNotSupportedException(exchange)
}

class CandlesNotSupportedException(exchange: String) : UnsupportedOperationException("$exchange does not support candle backfill")
