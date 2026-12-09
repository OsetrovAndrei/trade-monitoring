package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Tick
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

    /** Trades for exchange tickers (`BTCUSDT`). Tickers are passed in the form the exchange expects. */
    fun trades(tickers: Collection<String>): Flow<Tick>
}
