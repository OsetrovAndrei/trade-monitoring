package app.trademonitoring.server.instruments

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.Instrument
import app.trademonitoring.contract.InstrumentSearchResponse
import app.trademonitoring.contract.InstrumentType
import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.ContentPreferences
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.InstrumentSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstrumentsTest {
    private fun crypto(ex: String, ticker: String, base: String, quote: String) = classify(ex, ticker, base, quote, listsXStocks = ex == "BYBIT")!!

    private fun catalog() = InstrumentCatalog().apply {
        replace("BINANCE", listOf(
            crypto("BINANCE", "BTCUSDT", "BTC", "USDT"),
            crypto("BINANCE", "BTCUSDC", "BTC", "USDC"),
            crypto("BINANCE", "WBTCBTC", "WBTC", "BTC"),
            crypto("BINANCE", "ETHUSDT", "ETH", "USDT"),
            crypto("BINANCE", "BTCRUB", "BTC", "RUB"),
        ))
        replace("BYBIT", listOf(crypto("BYBIT", "AAPLXUSDT", "AAPLX", "USDT"), crypto("BYBIT", "BTCUSDT", "BTC", "USDT")))
    }

    @Test
    fun `xStock is linked to its underlying stock`() {
        val i = crypto("BYBIT", "AAPLXUSDT", "AAPLX", "USDT")
        assertEquals(InstrumentType.TOKENIZED_STOCK, i.type)
        assertEquals(Symbol("FINNHUB:AAPL"), i.underlying)
        assertEquals(ContentOrigin.US, i.origin)
        assertEquals("Apple (xStock)", i.name)
    }

    @Test
    fun `a venue without xStocks lists the lookalike as a coin`() {
        assertEquals(InstrumentType.CRYPTO, classify("BINANCE", "AAPLXUSDT", "AAPLX", "USDT")!!.type)
    }

    @Test
    fun `plain coins and lookalikes stay crypto`() {
        // XRP ends with no X-token of a known stock; "BTC" is not a stock+X pair.
        for ((t, b) in listOf("XRPUSDT" to "XRP", "BTCUSDT" to "BTC", "FOOXUSDT" to "FOOX")) {
            val i = crypto("BINANCE", t, b, "USDT")
            assertEquals(InstrumentType.CRYPTO, i.type)
            assertNull(i.underlying)
            assertEquals(ContentOrigin.GLOBAL, i.origin)
        }
    }

    @Test
    fun `ruble pairs are RU and unparsable tickers are skipped`() {
        assertEquals(ContentOrigin.RU, crypto("BINANCE", "BTCRUB", "BTC", "RUB").origin)
        assertNull(classify("BINANCE", "BAD TICKER", "BAD", "USDT"))
    }

    @Test
    fun `search ranks exact before prefix and the liquid quote first`() {
        val r = catalog().search("btc", 10).map { it.symbol.value }
        assertEquals(listOf("BINANCE:BTCUSDT", "BYBIT:BTCUSDT", "BINANCE:BTCUSDC", "BINANCE:WBTCBTC"), r)
    }

    @Test
    fun `search finds an xStock by the stock ticker and by company name`() {
        assertEquals(listOf("BYBIT:AAPLXUSDT"), catalog().search("AAPL", 10).map { it.symbol.value })
        assertEquals(listOf("BYBIT:AAPLXUSDT"), catalog().search("apple", 10).map { it.symbol.value })
    }

    @Test
    fun `Russian instruments are hidden unless asked for`() {
        val c = catalog()
        assertTrue(c.search("btc", 10).none { it.origin == ContentOrigin.RU })
        assertTrue(c.search("btc", 10, ContentPreferences(showRussianContent = true)).any { it.origin == ContentOrigin.RU })
        assertTrue(c.get(listOf(Symbol("BINANCE:BTCRUB"))).isEmpty())
        assertEquals(1, c.get(listOf(Symbol("BINANCE:BTCRUB")), ContentPreferences(true)).size)
    }

    @Test
    fun `blank query and zero limit match nothing, limit cuts`() {
        val c = catalog()
        assertTrue(c.search("  ", 10).isEmpty())
        assertTrue(c.search("btc", 0).isEmpty())
        assertEquals(2, c.search("btc", 2).size)
    }

    @Test
    fun `replace swaps one venue and keeps the others`() {
        val c = catalog()
        c.replace("BYBIT", emptyList())
        assertTrue(c.search("aapl", 10).isEmpty())
        assertFalse(c.search("eth", 10).isEmpty())
    }

    private fun mockClient(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        HttpClient(MockEngine { respond(body, status, headersOf("Content-Type", "application/json")) })

    @Test
    fun `binance source keeps trading spot pairs`() = runBlocking<Unit> {
        val json = """{"timezone":"UTC","symbols":[
            {"symbol":"BTCUSDT","status":"TRADING","baseAsset":"BTC","quoteAsset":"USDT","isSpotTradingAllowed":true},
            {"symbol":"OLDUSDT","status":"BREAK","baseAsset":"OLD","quoteAsset":"USDT","isSpotTradingAllowed":true},
            {"symbol":"MARGUSDT","status":"TRADING","baseAsset":"MARG","quoteAsset":"USDT","isSpotTradingAllowed":false}]}"""
        val list = BinanceInstrumentSource(mockClient(json)).instruments()
        assertEquals(listOf("BINANCE:BTCUSDT"), list.map { it.symbol.value })
    }

    @Test
    fun `bybit source reads xStocks and fails on an error code or HTTP error`() = runBlocking<Unit> {
        val ok = """{"retCode":0,"retMsg":"OK","result":{"category":"spot","list":[
            {"symbol":"TSLAXUSDT","baseCoin":"TSLAX","quoteCoin":"USDT","status":"Trading"},
            {"symbol":"DEADUSDT","baseCoin":"DEAD","quoteCoin":"USDT","status":"Closed"}]}}"""
        val list = BybitInstrumentSource(mockClient(ok)).instruments()
        assertEquals(listOf("BYBIT:TSLAXUSDT"), list.map { it.symbol.value })
        assertEquals(Symbol("FINNHUB:TSLA"), list.single().underlying)

        val failed = runCatching { BybitInstrumentSource(mockClient("""{"retCode":10001,"retMsg":"bad"}""")).instruments() }
        assertTrue(failed.isFailure)
        assertTrue(runCatching { BybitInstrumentSource(mockClient("oops", HttpStatusCode.BadGateway)).instruments() }.isFailure)
    }

    private class FakeSource(override val exchange: String, val answers: ArrayDeque<() -> List<Instrument>>) : InstrumentSource {
        override suspend fun instruments(): List<Instrument> = answers.removeFirst()()
    }

    @Test
    fun `a failing or empty refresh keeps the previous list`() = runBlocking<Unit> {
        val c = InstrumentCatalog()
        val src = FakeSource("BINANCE", ArrayDeque(listOf(
            { listOf(crypto("BINANCE", "BTCUSDT", "BTC", "USDT")) },
            { error("down") },
            { emptyList() },
        )))
        val r = CatalogRefresher(listOf(src), c)
        assertTrue(r.refreshOnce(src))
        assertFalse(r.refreshOnce(src))
        assertFalse(r.refreshOnce(src))
        assertEquals(1, c.size)
    }

    @Test
    fun `REST search follows the contract and applies the Russian toggle`() = testApplication {
        val c = catalog()
        application {
            install(ContentNegotiation) { json(ContractJson) }
            install(StatusPages) {
                exception<IllegalArgumentException> { call, e -> call.respond(HttpStatusCode.BadRequest, mapOf("error" to e.message.orEmpty())) }
            }
            routing { instrumentRoutes(c) }
        }
        suspend fun search(path: String): InstrumentSearchResponse = ContractJson.decodeFromString(client.get(path).bodyAsText())

        val plain = search("/v1/instruments/search?q=btc")
        assertTrue(plain.items.isNotEmpty() && plain.items.none { it.origin == ContentOrigin.RU })
        val ru = search("/v1/instruments/search?q=btcrub&showRussianContent=true")
        assertEquals(listOf("BINANCE:BTCRUB"), ru.items.map { it.symbol.value })
        assertTrue(search("/v1/instruments/search?q=btcrub").items.isEmpty())
        assertEquals(1, search("/v1/instruments/search?q=btc&limit=1").items.size)
        assertEquals(HttpStatusCode.BadRequest, client.get("/v1/instruments/search?q=btc&limit=0").status)
        assertEquals(HttpStatusCode.BadRequest, client.get("/v1/instruments/search?q=btc&limit=abc").status)

        assertEquals(listOf("BYBIT:AAPLXUSDT"), search("/v1/instruments?symbols=BYBIT:AAPLXUSDT,NOPE:XYZ").items.map { it.symbol.value })
        assertEquals(HttpStatusCode.BadRequest, client.get("/v1/instruments?symbols=garbage").status)
        assertNotNull(search("/v1/instruments?symbols=").items)
    }
}
