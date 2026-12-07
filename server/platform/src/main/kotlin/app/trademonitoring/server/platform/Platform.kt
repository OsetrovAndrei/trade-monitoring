package app.trademonitoring.server.platform

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.HealthResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import org.slf4j.event.Level

/** Common setup for every service: JSON, request logging, error handling, `/health`. */
fun Application.installPlatform(config: ServiceConfig) {
    install(ContentNegotiation) { json(ContractJson) }
    install(CallLogging) {
        level = Level.INFO
        filter { it.request.path() != "/health" }
    }
    install(StatusPages) {
        exception<IllegalArgumentException> { call, e ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to (e.message ?: "bad request")))
        }
    }
    routing {
        get("/health") {
            call.respond(HealthResponse(service = config.serviceName, status = "ok", version = config.version))
        }
    }
}
