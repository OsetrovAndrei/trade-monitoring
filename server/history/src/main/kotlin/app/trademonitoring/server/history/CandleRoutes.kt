package app.trademonitoring.server.history

import app.trademonitoring.contract.ApiError
import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** `GET /v1/candles?symbol=&timeframe=&beforeMs=&limit=` as contract v1 describes it. */
fun Route.candleRoutes(history: HistoryService) {
    get(ApiPaths.CANDLES) {
        val q = call.request.queryParameters
        val symbol = q[ApiPaths.Query.SYMBOL]?.let { Symbol.parseOrNull(it) }
            ?: return@get call.respond(HttpStatusCode.BadRequest, ApiError("bad_symbol", "symbol must look like EXCHANGE:TICKER"))
        val timeframe = q[ApiPaths.Query.TIMEFRAME]?.let { Timeframe.fromCode(it) }
            ?: return@get call.respond(HttpStatusCode.BadRequest, ApiError("bad_timeframe", "timeframe must be one of ${Timeframe.entries.joinToString { it.code }}"))
        val beforeMs = q[ApiPaths.Query.BEFORE_MS]?.let {
            it.toLongOrNull() ?: return@get call.respond(HttpStatusCode.BadRequest, ApiError("bad_before", "beforeMs must be a number"))
        }
        val limit = q[ApiPaths.Query.LIMIT]?.let {
            it.toIntOrNull()?.takeIf { n -> n > 0 } ?: return@get call.respond(HttpStatusCode.BadRequest, ApiError("bad_limit", "limit must be a positive number"))
        } ?: ApiPaths.DEFAULT_LIMIT
        call.respond(history.page(symbol, timeframe, beforeMs, limit))
    }
}
