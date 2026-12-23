package app.trademonitoring.server.market

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.exchangeHttpClient
import app.trademonitoring.server.exchange.loadExchangeProviders
import app.trademonitoring.server.exchange.selectProviders
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installHostedModules
import app.trademonitoring.server.platform.loadHostedModules
import app.trademonitoring.server.platform.installPlatform
import io.ktor.client.HttpClient
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlin.time.Duration.Companion.seconds

/**
 * The market service: exchange adapters, candle aggregator, analytics and the client WebSocket gateway.
 * Exchange adapters and hosted modules are found on the classpath at startup (ServiceLoader), so this file knows no exchange by name.
 * A symbol a client subscribes to and the configured feeds lack is streamed on demand ([OnDemandStreams]).
 * Trades go to the bus, candles are built from them, the gateway forwards both to subscribed clients,
 * and closed candles for backfill are served from the adapters' REST APIs.
 */
fun main() {
    val config = ServiceConfig.fromEnv("market", defaultPort = 8081)
    val bus = config.createEventBus()
    val http = exchangeHttpClient()
    val marketConfig = MarketConfig.fromEnv()
    val feeds = createFeeds(marketConfig, http)
    embeddedServer(Netty, port = config.port) {
        marketModule(config, bus, feeds, hosted = loadHostedModules(), hostContext = HostContext(bus, marketConfig.env))
    }.start(wait = true)
}

/** Builds the feeds of the exchanges `EXCHANGES` selects from the providers found on the classpath; an unknown name fails. */
/** The name hosted modules use to say they run inside this service. */
const val HOST = "market"

fun createFeeds(
    config: MarketConfig,
    http: HttpClient,
    providers: List<ExchangeProvider> = loadExchangeProviders(),
): List<ExchangeFeed> = selectProviders(config.exchanges, providers).map { it.create(http, config.env) }

fun Application.marketModule(
    config: ServiceConfig,
    bus: EventBus,
    feeds: List<ExchangeFeed> = emptyList(),
    hosted: List<HostedModule> = emptyList(),
    hostContext: HostContext = HostContext(bus, emptyMap()),
) {
    installPlatform(config)
    val aggregator = CandleAggregator()
    val adapters = feeds.associate { it.adapter.exchange to it.adapter }
    // One REST request per second and exchange is what the strictest venue (Kraken) allows without a key.
    val rest = adapters.keys.associateWith { Throttle(1.seconds) }
    val onDemand = OnDemandStreams(
        scope = this,
        feeds = feeds,
        publish = { bus.publishTick(it) },
        // Without this the day's candle of a just opened symbol would show only the trades since now.
        onStart = { adapter, symbol ->
            val now = System.currentTimeMillis()
            aggregator.seed(symbol, earlierCandles(adapter, symbol, now, rest[adapter.exchange]), now)
        },
        onStop = aggregator::forget,
    )
    installRealtimeGateway(bus, onDemand, aggregator::forming)
    installExchangeStatus(feeds)
    startIngestion(feeds, bus)
    startCandlePublisher(bus, aggregator, repair = { venueCandle(adapters[it.symbol.exchange], it, rest[it.symbol.exchange]) })
    startBackfillResponder(feeds.map { it.adapter }, bus)
    installHostedModules(HOST, hostContext, hosted)
}
