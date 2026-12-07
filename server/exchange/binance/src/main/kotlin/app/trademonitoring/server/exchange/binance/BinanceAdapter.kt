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
 * Binance spot: aggregated trades `<ticker>@aggTrade` over a combined stream.
 * The subscription lives in the URL, so nothing needs to be re-sent after a reconnect.
 * Binance drives the heartbeat (server pings), Ktor answers pongs itself.
 * Binance drops connections every 24 hours; that is an ordinary reconnect.
 */
class BinanceAdapter(
    private val client: HttpClient,
    private val baseUrl: String = "wss://stream.binance.com:9443",
    private val streamsPerConnection: Int = 200,
) : ExchangeAdapter {
    override val exchange: String = "BINANCE"
    override val status: StreamStatusRegistry = StreamStatusRegistry()

    init {
        require(streamsPerConnection in 1..1024) { "Binance allows up to 1024 streams per connection" }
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
