package app.trademonitoring.server.market

import app.trademonitoring.server.exchange.binance.BinanceAdapter
import app.trademonitoring.server.exchange.bybit.BybitAdapter
import app.trademonitoring.server.exchange.exchangeHttpClient
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.client.HttpClient
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * The market service: exchange adapters, candle aggregator, analytics and the client WebSocket gateway.
 * Now: Binance and Bybit spot trades go to the bus, candles are built from them, and the gateway forwards both to subscribed clients.
 */
fun main() {
    val config = ServiceConfig.fromEnv("market", defaultPort = 8081)
    val bus = config.createEventBus()
    val http = exchangeHttpClient()
    val feeds = createFeeds(MarketConfig.fromEnv(), http)
    embeddedServer(Netty, port = config.port) { marketModule(config, bus, feeds) }.start(wait = true)
}

fun createFeeds(config: MarketConfig, http: HttpClient): List<ExchangeFeed> = buildList {
    if (MarketConfig.BINANCE in config.exchanges) {
        val adapter = config.binanceUrl?.let { BinanceAdapter(http, baseUrl = it) } ?: BinanceAdapter(http)
        add(ExchangeFeed(adapter, config.binanceSymbols))
    }
    if (MarketConfig.BYBIT in config.exchanges) {
        val adapter = config.bybitUrl?.let { BybitAdapter(http, url = it) } ?: BybitAdapter(http)
        add(ExchangeFeed(adapter, config.bybitSymbols))
    }
}

fun Application.marketModule(config: ServiceConfig, bus: EventBus, feeds: List<ExchangeFeed> = emptyList()) {
    installPlatform(config)
    installRealtimeGateway(bus)
    installExchangeStatus(feeds)
    startIngestion(feeds, bus)
    startCandlePublisher(bus)
}
