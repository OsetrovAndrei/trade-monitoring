package app.trademonitoring.contract

/**
 * Where each service lives under the one base URL the app is configured with.
 *
 * Every service owns a path prefix. A reverse proxy (Caddy in `docker-compose.yml` and on the VPS) routes by prefix
 * and strips it, so a service serves its routes at the root and never knows its prefix. The app always builds a URL
 * as `baseUrl + prefix + route`, e.g. `https://host/core/v1/candles`.
 *
 * Routes below are relative to the service. REST routes are `GET` with query parameters.
 */
object ApiPaths {
    const val MARKET = "/market"
    const val CORE = "/core"
    const val ASSISTANT = "/assistant"
    const val WORKERS = "/workers"

    /** The single WebSocket (market service). */
    const val WS_MARKET = "/ws/v1/market"

    /** Candle history (core API): [CandleHistoryResponse]. Query: [Query.SYMBOL], [Query.TIMEFRAME], [Query.BEFORE_MS], [Query.LIMIT]. */
    const val CANDLES = "/v1/candles"

    /** Instrument search (market): [InstrumentSearchResponse]. Query: [Query.Q], [Query.LIMIT], [Query.SHOW_RU]. */
    const val INSTRUMENT_SEARCH = "/v1/instruments/search"

    /** Instruments by symbol (market): [InstrumentSearchResponse]. Query: [Query.SYMBOLS], [Query.SHOW_RU]. */
    const val INSTRUMENTS = "/v1/instruments"

    /** News feed (workers): [NewsFeedResponse]. Query: [Query.SYMBOLS], [Query.SOURCES], [Query.LANGUAGES], [Query.BEFORE_MS], [Query.LIMIT], [Query.SHOW_RU]. */
    const val NEWS = "/v1/news"

    /** Full path of a route, relative to the base URL. */
    fun marketPath(route: String): String = MARKET + route
    fun corePath(route: String): String = CORE + route
    fun workersPath(route: String): String = WORKERS + route

    /** Query parameter names. List values are comma-separated. */
    object Query {
        const val SYMBOL = "symbol"
        const val SYMBOLS = "symbols"
        const val TIMEFRAME = "timeframe"
        const val BEFORE_MS = "beforeMs"
        const val LIMIT = "limit"
        const val Q = "q"
        const val SOURCES = "sources"
        const val LANGUAGES = "languages"

        /** Default false. The server filters with `ContentPreferences.allows`. WS v1 has no such field. */
        const val SHOW_RU = "showRussianContent"
    }

    /** Page size limits shared by the paged endpoints. */
    const val DEFAULT_LIMIT = 100
    const val MAX_CANDLES_LIMIT = 1_000
    const val MAX_LIMIT = 200
}
