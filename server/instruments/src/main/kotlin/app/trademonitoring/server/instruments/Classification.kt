package app.trademonitoring.server.instruments

import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol

/** Stocks that venues list as tokens (xStocks): `AAPLX` tracks `AAPL`. Extend the map when a venue lists a new one. */
internal val XSTOCK_UNDERLYINGS: Map<String, String> = mapOf(
    "AAPL" to "Apple", "TSLA" to "Tesla", "NVDA" to "NVIDIA", "MSFT" to "Microsoft", "GOOGL" to "Alphabet",
    "AMZN" to "Amazon", "META" to "Meta Platforms", "COIN" to "Coinbase", "HOOD" to "Robinhood",
    "MSTR" to "Strategy", "CRCL" to "Circle", "SPY" to "SPDR S&P 500 ETF", "QQQ" to "Invesco QQQ ETF",
    "NFLX" to "Netflix", "AMD" to "AMD", "AVGO" to "Broadcom", "PLTR" to "Palantir", "ORCL" to "Oracle",
    "JPM" to "JPMorgan Chase", "KO" to "Coca-Cola", "PEP" to "PepsiCo", "WMT" to "Walmart", "DIS" to "Disney",
    "BA" to "Boeing", "INTC" to "Intel", "ADBE" to "Adobe", "CRM" to "Salesforce", "UBER" to "Uber",
    "LLY" to "Eli Lilly", "UNH" to "UnitedHealth", "XOM" to "Exxon Mobil", "PFE" to "Pfizer", "JNJ" to "Johnson & Johnson",
    "GME" to "GameStop", "MCD" to "McDonald's", "NKE" to "Nike", "BAC" to "Bank of America", "GS" to "Goldman Sachs",
    "PYPL" to "PayPal", "TSM" to "TSMC", "ABBV" to "AbbVie", "CVX" to "Chevron",
)

/** Quote currencies of Russian pairs: such instruments are tagged [ContentOrigin.RU]. */
private val RU_QUOTES = setOf("RUB", "RUR")

/** Stock quotes come from Finnhub (stream 2.6), so that is the venue of an xStock's underlying. */
private const val UNDERLYING_EXCHANGE = "FINNHUB"

/**
 * Turns a venue's spot pair into an [Instrument], or null when its ticker does not fit a [Symbol].
 * On a venue that lists xStocks ([listsXStocks]), a pair whose base asset is a known stock plus `X` is a tokenized
 * stock linked to that stock; elsewhere such a name is an ordinary coin.
 * The venues publish no coin names, so a coin is named by its base asset.
 */
internal fun classify(exchange: String, ticker: String, baseAsset: String, quoteAsset: String, listsXStocks: Boolean = false): Instrument? {
    val symbol = Symbol.parseOrNull("${exchange.uppercase()}:$ticker") ?: return null
    val base = baseAsset.uppercase()
    val quote = quoteAsset.uppercase()
    val stock = base.removeSuffix("X").takeIf { listsXStocks && base.endsWith("X") && it in XSTOCK_UNDERLYINGS }
    val origin = if (quote in RU_QUOTES) ContentOrigin.RU else if (stock != null) ContentOrigin.US else ContentOrigin.GLOBAL
    return if (stock != null) {
        Instrument(
            symbol = symbol,
            name = "${XSTOCK_UNDERLYINGS.getValue(stock)} (xStock)",
            type = InstrumentType.TOKENIZED_STOCK,
            baseAsset = base,
            quoteAsset = quote,
            origin = origin,
            underlying = Symbol.of(UNDERLYING_EXCHANGE, stock),
        )
    } else {
        Instrument(symbol, name = base, type = InstrumentType.CRYPTO, baseAsset = base, quoteAsset = quote, origin = origin)
    }
}
