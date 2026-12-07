package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Tick
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.exchange.StreamSpec
import app.trademonitoring.server.exchange.StreamStatusRegistry
import app.trademonitoring.server.exchange.tickStream
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration.Companion.seconds

/**
 * Спот Binance: поток агрегированных сделок `<ticker>@aggTrade` через комбинированный стрим.
 * Подписка задаётся в URL, поэтому после переподключения ничего досылать не нужно.
 * Пульсацию ведёт Binance (ping от сервера), Ktor отвечает pong сам.
 * Binance рвёт соединение раз в 24 часа, это обычное переподключение.
 */
class BinanceAdapter(
    private val client: HttpClient,
    private val baseUrl: String = "wss://stream.binance.com:9443",
    private val streamsPerConnection: Int = 200,
) : ExchangeAdapter {
    override val exchange: String = "BINANCE"
    override val status: StreamStatusRegistry = StreamStatusRegistry()

    init {
        require(streamsPerConnection in 1..1024) { "Binance допускает до 1024 стримов на соединение" }
    }

    override fun trades(tickers: Collection<String>): Flow<Tick> {
        val unique = tickers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (unique.isEmpty()) return emptyFlow()
        val specs = unique.chunked(streamsPerConnection).mapIndexed { i, chunk ->
            StreamSpec(
                name = "binance#$i",
                url = streamUrl(chunk),
                idleTimeout = 60.seconds,
                parse = BinanceMessages::parse,
            )
        }
        return client.tickStream(specs, status)
    }

    internal fun streamUrl(tickers: List<String>): String =
        "$baseUrl/stream?streams=" + tickers.joinToString("/") { "${it.lowercase()}@aggTrade" }
}
