package app.trademonitoring.server.exchange.kraken

import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeJson
import app.trademonitoring.server.exchange.InstrumentSource
import app.trademonitoring.server.exchange.XStocks
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

/** The xStocks of Kraken from `GET /0/public/AssetPairs`, each linked to the stock it tracks (`FINNHUB:AAPL`). */
class KrakenInstrumentSource(private val http: HttpClient, private val restUrl: String = "https://api.kraken.com") : InstrumentSource {
    override val exchange = "KRAKEN"

    @Serializable
    private class Reply(val error: List<String> = emptyList(), val result: Map<String, Pair> = emptyMap())

    @Serializable
    private class Pair(val wsname: String? = null)

    override suspend fun instruments(): List<Instrument> {
        val response = http.get("$restUrl/0/public/AssetPairs") { parameter("aclass_base", "tokenized_asset") }
        check(response.status.isSuccess()) { "Kraken AssetPairs answered ${response.status}" }
        val reply = ExchangeJson.decodeFromString<Reply>(response.bodyAsText())
        check(reply.error.isEmpty()) { "Kraken AssetPairs failed: ${reply.error.joinToString()}" }
        return reply.result.values.mapNotNull { instrument(it.wsname ?: return@mapNotNull null) }
    }

    private fun instrument(wsname: String): Instrument? {
        val ticker = KrakenSymbols.ticker(wsname) ?: return null
        // Regional listings such as `AIR.FRx` are left out: a dot would split the bus subject of the ticker.
        if ('.' in ticker) return null
        val symbol = Symbol.parseOrNull("$exchange:$ticker") ?: return null
        val (base, quote) = wsname.uppercase().split('/')
        val stock = base.removeSuffix("X")
        return Instrument(
            symbol = symbol,
            name = "${XStocks.NAMES[stock] ?: stock} (xStock)",
            type = InstrumentType.TOKENIZED_STOCK,
            baseAsset = base,
            quoteAsset = quote,
            origin = ContentOrigin.US,
            underlying = Symbol.parseOrNull("FINNHUB:$stock"),
        )
    }
}
