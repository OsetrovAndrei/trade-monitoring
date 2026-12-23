package app.trademonitoring.server.instruments

import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.XStocks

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
    val stock = base.removeSuffix("X").takeIf { listsXStocks && base.endsWith("X") && it in XStocks.NAMES }
    val origin = if (quote in RU_QUOTES) ContentOrigin.RU else if (stock != null) ContentOrigin.US else ContentOrigin.GLOBAL
    return if (stock != null) {
        Instrument(
            symbol = symbol,
            name = "${XStocks.NAMES.getValue(stock)} (xStock)",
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
