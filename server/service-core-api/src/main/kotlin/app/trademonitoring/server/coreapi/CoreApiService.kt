package app.trademonitoring.server.coreapi

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import app.trademonitoring.server.platform.installHostedModules
import app.trademonitoring.server.platform.loadHostedModules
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
    embeddedServer(Netty, port = config.port) { coreapiModule(config, bus, hosted = loadHostedModules(), hostContext = HostContext(bus, System.getenv())) }.start(wait = true)
}

/** The name hosted modules use to say they run inside this service. */
const val HOST = "core-api"

fun Application.coreapiModule(
    config: ServiceConfig,
    bus: EventBus,
    hosted: List<HostedModule> = emptyList(),
    hostContext: HostContext = HostContext(bus, emptyMap()),
) {
    installPlatform(config)
    installHostedModules(HOST, hostContext, hosted)
}
