package app.trademonitoring.server.instruments

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.Instrument
import app.trademonitoring.server.exchange.InstrumentSource
import app.trademonitoring.server.exchange.InstrumentSourceProvider
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

/** Spot pairs of Binance from the public `exchangeInfo`. `BINANCE_REST_URL` points it at a mirror. */
class BinanceInstrumentSource(private val http: HttpClient, private val baseUrl: String = "https://api.binance.com") : InstrumentSource {
    override val exchange = "BINANCE"

    @Serializable
    private class Info(val symbols: List<Item> = emptyList())

    @Serializable
    private class Item(val symbol: String, val status: String, val baseAsset: String, val quoteAsset: String, val isSpotTradingAllowed: Boolean = true)

    override suspend fun instruments(): List<Instrument> {
        val response = http.get("$baseUrl/api/v3/exchangeInfo") { parameter("permissions", "SPOT") }
        check(response.status.isSuccess()) { "Binance exchangeInfo answered ${response.status}" }
        return ContractJson.decodeFromString<Info>(response.bodyAsText()).symbols
            .filter { it.status == "TRADING" && it.isSpotTradingAllowed }
            .mapNotNull { classify(exchange, it.symbol, it.baseAsset, it.quoteAsset) }
    }
}

/** Spot pairs of Bybit (xStocks included) from v5 `instruments-info`. `BYBIT_REST_URL` points it at another host. */
class BybitInstrumentSource(private val http: HttpClient, private val baseUrl: String = "https://api.bybit.com") : InstrumentSource {
    override val exchange = "BYBIT"

    @Serializable
    private class Reply(val retCode: Int, val retMsg: String = "", val result: Result? = null)

    @Serializable
    private class Result(val list: List<Item> = emptyList())

    @Serializable
    private class Item(val symbol: String, val baseCoin: String, val quoteCoin: String, val status: String = "Trading")

    override suspend fun instruments(): List<Instrument> {
        val response = http.get("$baseUrl/v5/market/instruments-info") { parameter("category", "spot") }
        check(response.status.isSuccess()) { "Bybit instruments-info answered ${response.status}" }
        val reply = ContractJson.decodeFromString<Reply>(response.bodyAsText())
        check(reply.retCode == 0) { "Bybit instruments-info failed: ${reply.retCode} ${reply.retMsg}" }
        return reply.result?.list.orEmpty()
            .filter { it.status == "Trading" || it.status == "1" }
            .mapNotNull { classify(exchange, it.symbol, it.baseCoin, it.quoteCoin, listsXStocks = true) }
    }
}

class BinanceInstrumentSourceProvider : InstrumentSourceProvider {
    override val name = "binance"
    override fun create(http: HttpClient, env: Map<String, String>): InstrumentSource =
        env["BINANCE_REST_URL"]?.takeIf { it.isNotBlank() }?.let { BinanceInstrumentSource(http, it.trimEnd('/')) } ?: BinanceInstrumentSource(http)
}

class BybitInstrumentSourceProvider : InstrumentSourceProvider {
    override val name = "bybit"
    override fun create(http: HttpClient, env: Map<String, String>): InstrumentSource =
        env["BYBIT_REST_URL"]?.takeIf { it.isNotBlank() }?.let { BybitInstrumentSource(http, it.trimEnd('/')) } ?: BybitInstrumentSource(http)
}
