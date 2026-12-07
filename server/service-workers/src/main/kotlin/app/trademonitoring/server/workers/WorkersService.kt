package app.trademonitoring.server.workers

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * The workers service: news ingestion, alert evaluation, notifications (FCM, Telegram), portfolio sync.
 */
fun main() {
    val config = ServiceConfig.fromEnv("workers", defaultPort = 8084)
    val bus = config.createEventBus()
    embeddedServer(Netty, port = config.port) { workersModule(config, bus) }.start(wait = true)
}

@Suppress("UNUSED_PARAMETER")
fun Application.workersModule(config: ServiceConfig, bus: EventBus) {
    installPlatform(config)
}
