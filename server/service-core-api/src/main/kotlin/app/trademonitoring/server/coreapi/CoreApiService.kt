package app.trademonitoring.server.coreapi

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * The core-api service: sign-in, workspaces, portfolio, alert rules, candle history, calendar, replay.
 */
fun main() {
    val config = ServiceConfig.fromEnv("core-api", defaultPort = 8082)
    val bus = config.createEventBus()
    embeddedServer(Netty, port = config.port) { coreapiModule(config, bus) }.start(wait = true)
}

@Suppress("UNUSED_PARAMETER")
fun Application.coreapiModule(config: ServiceConfig, bus: EventBus) {
    installPlatform(config)
}
