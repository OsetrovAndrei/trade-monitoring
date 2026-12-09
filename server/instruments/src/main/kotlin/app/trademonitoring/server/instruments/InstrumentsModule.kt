package app.trademonitoring.server.instruments

import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.core.model.ContentPreferences
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.InstrumentSource
import app.trademonitoring.server.exchange.exchangeHttpClient
import app.trademonitoring.server.exchange.loadExchangeProviders
import app.trademonitoring.server.exchange.loadInstrumentSources
import app.trademonitoring.server.exchange.parseTickers
import app.trademonitoring.server.exchange.selectProviders
import app.trademonitoring.server.platform.HostContext
import app.trademonitoring.server.platform.HostedModule
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.launch

/**
 * The instrument catalog hosted by the market service: refreshes from the venues of `EXCHANGES` and serves search.
 * Until a venue's first load succeeds (for example when it cannot be reached) its instruments are simply absent.
 */
class InstrumentsModule : HostedModule {
    override val name = "instruments"
    override val host = "market"

    override fun install(application: Application, context: HostContext) {
        val env = context.env
        val exchanges = selectProviders(env["EXCHANGES"]?.let { parseTickers(it).map(String::lowercase).toSet() }, loadExchangeProviders())
            .map { it.name }.toSet()
        val http = exchangeHttpClient()
        val sources = loadInstrumentSources(http, env, exchanges)
        val catalog = InstrumentCatalog()
        application.routing { instrumentRoutes(catalog) }
        application.launch { CatalogRefresher(sources, catalog).run() }
        application.monitor.subscribe(ApplicationStopped) { http.close() }
    }
}

/**
 * `GET /v1/instruments/search?q=&limit=&showRussianContent=` and `GET /v1/instruments?symbols=&showRussianContent=`
 * (contract v1). Bad `limit` or `symbols` answer 400 through the platform's error handling.
 */
fun Route.instrumentRoutes(catalog: InstrumentCatalog) {
    get(ApiPaths.INSTRUMENT_SEARCH) {
        val q = call.request.queryParameters[ApiPaths.Query.Q].orEmpty()
        val limit = call.request.queryParameters[ApiPaths.Query.LIMIT]?.let {
            requireNotNull(it.toIntOrNull()) { "limit must be a number" }.also { n -> require(n in 1..ApiPaths.MAX_LIMIT) { "limit must be 1..${ApiPaths.MAX_LIMIT}" } }
        } ?: ApiPaths.DEFAULT_LIMIT
        call.respond(InstrumentSearchResponse(catalog.search(q, limit, call.preferences())))
    }
    get(ApiPaths.INSTRUMENTS) {
        val raw = call.request.queryParameters[ApiPaths.Query.SYMBOLS].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        require(raw.size <= ApiPaths.MAX_LIMIT) { "at most ${ApiPaths.MAX_LIMIT} symbols" }
        val symbols = raw.map { requireNotNull(Symbol.parseOrNull(it)) { "bad symbol: $it" } }
        call.respond(InstrumentSearchResponse(catalog.get(symbols, call.preferences())))
    }
}

private fun io.ktor.server.application.ApplicationCall.preferences() =
    ContentPreferences(showRussianContent = request.queryParameters[ApiPaths.Query.SHOW_RU]?.toBooleanStrictOrNull() ?: false)
