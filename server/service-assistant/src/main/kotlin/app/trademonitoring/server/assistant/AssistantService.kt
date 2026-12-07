package app.trademonitoring.server.assistant

import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.ServiceConfig
import app.trademonitoring.server.platform.installPlatform
import io.ktor.server.application.Application
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty

/**
 * Сервис assistant: ИИ-помощник на Claude (официальный Java SDK), ответы потоком через SSE. Выключен по умолчанию; модуль появится на этапе 4.
 */
fun main() {
    val config = ServiceConfig.fromEnv("assistant", defaultPort = 8083)
    val bus = config.createEventBus()
    embeddedServer(Netty, port = config.port) { assistantModule(config, bus) }.start(wait = true)
}

@Suppress("UNUSED_PARAMETER")
fun Application.assistantModule(config: ServiceConfig, bus: EventBus) {
    installPlatform(config)
}
