package app.trademonitoring.server.market

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * Сервис market: адаптеры бирж, агрегатор свечей, аналитика и WebSocket-шлюз для клиентов.
 * Адаптеры бирж появятся на неделях 6–8; сейчас шлюз раздаёт то, что приходит в шину.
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
