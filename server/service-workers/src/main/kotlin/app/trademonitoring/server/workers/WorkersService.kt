package app.trademonitoring.server.workers

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installHostedModules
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

fun Application.workersModule(config: ServiceConfig, bus: EventBus, env: Map<String, String> = System.getenv()) {
    installPlatform(config)
    installHostedModules("workers", HostContext(bus, env))
}
