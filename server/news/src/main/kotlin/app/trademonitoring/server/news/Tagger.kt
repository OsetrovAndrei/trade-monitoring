package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol

private fun words(vararg alternatives: String) =
    Regex("(?<![\\p{L}\\p{N}])(?:${alternatives.joinToString("|")})(?![\\p{L}\\p{N}])")

/** Crypto assets the feed recognises. Upper-case tickers and proper names are matched case-sensitively. */
internal val CRYPTO: Map<String, Regex> = mapOf(
    "BTC" to words("BTC", "(?iu:bitcoin)", "(?iu:биткоин|биткойн|біткоїн|біткойн)\\p{L}{0,3}"),
    "ETH" to words("ETH", "(?iu:ethereum)", "Ether", "(?iu:эфириум|ефіріум|етеріум)\\p{L}{0,3}"),
    "SOL" to words("SOL", "Solana"),
    "XRP" to words("XRP", "Ripple"),
    "BNB" to words("BNB"),
    "DOGE" to words("DOGE", "Dogecoin"),
    "ADA" to words("ADA", "Cardano"),
    "TON" to words("TON", "Toncoin"),
    "TRX" to words("TRX", "Tron", "TRON"),
    "AVAX" to words("AVAX", "Avalanche"),
    "LINK" to words("Chainlink"),
    "DOT" to words("Polkadot"),
    "LTC" to words("LTC", "Litecoin"),
)

/** US stocks behind the tokenized stocks (xStocks). */
internal val STOCKS: Map<String, Regex> = mapOf(
    "AAPL" to words("AAPL", "Apple"),
    "TSLA" to words("TSLA", "Tesla"),
    "NVDA" to words("NVDA", "Nvidia", "NVIDIA"),
    "MSFT" to words("MSFT", "Microsoft"),
    "AMZN" to words("AMZN", "Amazon"),
    "GOOGL" to words("GOOGL", "Google", "Alphabet"),
    "META" to words("Meta Platforms", "Meta", "Facebook"),
    "NFLX" to words("NFLX", "Netflix"),
    "AMD" to words("AMD"),
    "INTC" to words("INTC", "Intel"),
    "COIN" to words("Coinbase"),
    "HOOD" to words("Robinhood"),
    "MSTR" to words("MSTR", "MicroStrategy"),
    "CRCL" to words("CRCL", "Circle Internet"),
)

private val COUNTRIES: Map<String, Regex> = mapOf(
    "US" to words("U\\.S\\.", "US", "SEC", "Federal Reserve", "США"),
    "UA" to words("Ukraine", "Ukrainian", "(?iu:украин|україн)\\p{L}{0,4}"),
    "EU" to words("European Union", "ECB", "MiCA", "ЕС", "ЄС", "ЕЦБ", "ЄЦБ", "(?iu:евросоюз|євросоюз)\\p{L}{0,3}"),
)

/** What an article is about. */
data class Tags(val assets: Set<String>, val countries: List<String>, val origin: ContentOrigin)

fun tag(article: Article, sourceOrigin: ContentOrigin): Tags {
    val text = listOfNotNull(article.title, article.summary).joinToString("\n")
    val assets = article.assets + (CRYPTO + STOCKS).filterValues { it.containsMatchIn(text) }.keys
    return Tags(
        assets = assets,
        countries = COUNTRIES.filterValues { it.containsMatchIn(text) }.keys.toList(),
        // Russian content is filtered by source, not by topic: news from other outlets that mentions Russia stays.
        origin = sourceOrigin,
    )
}

/** The symbol an item reports for an asset: the Binance USDT pair for crypto, the US listing for a stock. */
fun symbolOf(asset: String): Symbol =
    if (asset in STOCKS) Symbol.of("FINNHUB", asset) else Symbol.of("BINANCE", "${asset}USDT")

private val QUOTES = listOf("FDUSD", "USDT", "USDC", "TUSD", "DAI", "USD", "EUR", "TRY", "BTC", "ETH")

/** The asset a requested symbol stands for: `BYBIT:BTCUSDC` is `BTC`, the xStock `BYBIT:AAPLXUSDT` is `AAPL`. */
fun assetOf(symbol: Symbol): String {
    val ticker = symbol.ticker.uppercase()
    val bases = QUOTES.filter { ticker.length > it.length && ticker.endsWith(it) }.map { ticker.removeSuffix(it) }
    // `DOTUSD` also ends in the quote `TUSD`: a split that leaves a known asset wins.
    val base = bases.firstOrNull { it.known() != null } ?: bases.firstOrNull() ?: ticker
    return base.known() ?: base
}

private fun String.known(): String? = when {
    this in CRYPTO || this in STOCKS -> this
    endsWith("X") && dropLast(1) in STOCKS -> dropLast(1)
    else -> null
}
