package app.trademonitoring.server.exchange

import app.trademonitoring.contract.Tick
import kotlinx.coroutines.flow.Flow

/**
 * Адаптер одной биржи: превращает её публичный поток сделок в общие [Tick].
 * Поток не заканчивается сам: при обрыве адаптер переподключается с паузой ([Backoff]).
 * Остановить его можно только отменой корутины, которая его собирает.
 */
interface ExchangeAdapter {
    /** Код биржи в верхнем регистре, как в [app.trademonitoring.core.model.Symbol]: `BINANCE`, `BYBIT`. */
    val exchange: String

    /** Состояние соединений адаптера, для `/status/exchanges` и логов. */
    val status: StreamStatusRegistry

    /** Сделки по тикерам биржи (`BTCUSDT`). Тикеры передаются в том виде, в каком их ждёт биржа. */
    fun trades(tickers: Collection<String>): Flow<Tick>
}
