package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Tick
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.Heartbeat
import app.trademonitoring.server.exchange.StreamSpec
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.exchange.tickStream
import io.ktor.client.HttpClient
import io.ktor.websocket.Frame
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.seconds

/**
 * Bybit v5, публичный спотовый поток сделок (`publicTrade.<TICKER>`).
 * Токенизированные акции (xStocks, например `AAPLXUSDT`) на Bybit обычные спотовые пары,
 * поэтому идут тем же путём: достаточно добавить тикер в список.
 *
 * @param topicsPerConnection сколько тикеров держать на одном соединении.
 */
class BybitAdapter(
    private val client: HttpClient,
    private val url: String = "wss://stream.bybit.com/v5/public/spot",
    private val topicsPerConnection: Int = 100,
) : ExchangeAdapter {
    override val exchange = "BYBIT"
    override val status = StreamStatusRegistry()

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val unique = tickers.map { it.uppercase() }.distinct()
        if (unique.isEmpty()) return emptyFlow()
        val specs = unique.chunked(topicsPerConnection).mapIndexed { i, chunk ->
            StreamSpec(
                name = "bybit#$i",
                url = url,
                onOpen = { BybitMessages.subscribeRequests(chunk).forEach { outgoing.send(Frame.Text(it)) } },
                // Bybit рвёт соединение без пульсации; рекомендуют ping каждые 20 секунд.
                heartbeat = Heartbeat(20.seconds, BybitMessages.PING),
                idleTimeout = 60.seconds,
                parse = BybitMessages::parse,
            )
        }
        return client.tickStream(specs, status)
    }
}
