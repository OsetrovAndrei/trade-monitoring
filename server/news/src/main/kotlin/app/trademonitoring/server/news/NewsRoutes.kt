package app.trademonitoring.server.news

import app.trademonitoring.contract.ApiError
import app.trademonitoring.contract.ApiPaths
import app.trademonitoring.contract.NewsFeedResponse
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.ContentPreferences
import app.trademonitoring.core.model.Symbol
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Year 2286: far beyond any news, well inside what PostgreSQL stores. */
private const val MAX_TIME_MS = 9_999_999_999_999L

/** `GET /v1/news?symbols=&sources=&languages=&beforeMs=&limit=&showRussianContent=` as contract v1 describes it. */
fun Route.newsRoutes(store: NewsStore) {
    get(ApiPaths.NEWS) {
        val q = call.request.queryParameters
        fun list(name: String) = q[name].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        suspend fun bad(code: String, message: String) = call.respond(HttpStatusCode.BadRequest, ApiError(code, message))

        val symbols = list(ApiPaths.Query.SYMBOLS).map { Symbol.parseOrNull(it) ?: return@get bad("bad_symbol", "symbols must look like EXCHANGE:TICKER") }
        if (symbols.size > ApiPaths.MAX_LIMIT) return@get bad("bad_symbol", "at most ${ApiPaths.MAX_LIMIT} symbols")
        val beforeMs = q[ApiPaths.Query.BEFORE_MS]?.let { it.toLongOrNull()?.takeIf { ms -> ms in 0..MAX_TIME_MS } ?: return@get bad("bad_before", "beforeMs must be a time in milliseconds") }
        val limit = q[ApiPaths.Query.LIMIT]?.let {
            it.toIntOrNull()?.takeIf { n -> n in 1..ApiPaths.MAX_LIMIT } ?: return@get bad("bad_limit", "limit must be 1..${ApiPaths.MAX_LIMIT}")
        } ?: ApiPaths.DEFAULT_LIMIT
        val preferences = ContentPreferences(showRussianContent = q[ApiPaths.Query.SHOW_RU]?.toBooleanStrictOrNull() ?: false)

        val items = withContext(Dispatchers.IO) {
            store.page(
                NewsQuery(
                    assets = symbols.map(::assetOf).toSet(),
                    sources = list(ApiPaths.Query.SOURCES),
                    languages = list(ApiPaths.Query.LANGUAGES).map { it.lowercase() },
                    excludedOrigins = ContentOrigin.entries.filterNot(preferences::allows).toSet(),
                    beforeMs = beforeMs,
                    limit = limit,
                ),
            )
        }
        // A short page is the last one; a full one may be followed by an empty page.
        call.respond(NewsFeedResponse(items, items.lastOrNull()?.publishedAtMs?.takeIf { items.size >= limit }))
    }
}
