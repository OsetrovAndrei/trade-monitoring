package app.trademonitoring.server.market

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * The market service: exchange adapters, candle aggregator, analytics and the client WebSocket gateway.
 * Exchange adapters arrive in weeks 6–8; for now the gateway forwards whatever reaches the bus.
 */
fun main() {
    val config = ServiceConfig.fromEnv("market", defaultPort = 8081)
    val bus = config.createEventBus()
    embeddedServer(Netty, port = config.port) { marketModule(config, bus) }.start(wait = true)
}

fun Application.marketModule(config: ServiceConfig, bus: EventBus) {
    installPlatform(config)
    installRealtimeGateway(bus)
}
