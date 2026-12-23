package app.trademonitoring.core.network

import app.trademonitoring.contract.ContractFixtures
import app.trademonitoring.core.common.DefaultAppDispatchers
import app.trademonitoring.core.common.Result
import app.trademonitoring.core.common.SingleAppDispatchers
import app.trademonitoring.core.common.errorOrNull
import app.trademonitoring.core.common.getOrNull
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.core.testing.FakeSettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HttpMarketApiTest {
    private val server = MockWebServer()
    private lateinit var settings: FakeSettingsRepository
    private lateinit var api: HttpMarketApi

    @Before
    fun setUp() {
        server.start()
        val base = server.url("/").toString().trimEnd('/')
        settings = FakeSettingsRepository(AppSettings(serverUrl = base, accessToken = "tok"))
        api = HttpMarketApi(OkHttpClient(), settings, DefaultAppDispatchers)
    }

    @After
    fun tearDown() = server.close()

    private fun json(name: String, code: Int = 200) =
        MockResponse.Builder().code(code).body(ContractFixtures.load(name)).build()

    @Test
    fun `the response is read on the io dispatcher`() = runBlocking<Unit> {
        var dispatched = 0
        val io = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                Dispatchers.IO.dispatch(context, block)
            }
        }
        server.enqueue(json("rest/candles"))
        val api = HttpMarketApi(OkHttpClient(), settings, SingleAppDispatchers(io))

        assertTrue(api.candles(Symbol("BINANCE:BTCUSDT"), Timeframe.M5).getOrNull() != null)
        assertTrue(dispatched > 0)
    }

    @Test
    fun `candles go to the core prefix with the contract query and the token`() = runBlocking<Unit> {
        server.enqueue(json("rest/candles"))
        val result = api.candles(Symbol("BINANCE:BTCUSDT"), Timeframe.M5, beforeMs = 1_700_000_000_000, limit = 50)

        assertTrue(result.getOrNull()!!.candles.isNotEmpty())
        val request = server.takeRequest()
        assertEquals("/core/v1/candles", request.url.encodedPath)
        assertEquals("BINANCE:BTCUSDT", request.url.queryParameter("symbol"))
        assertEquals("5m", request.url.queryParameter("timeframe"))
        assertEquals("1700000000000", request.url.queryParameter("beforeMs"))
        assertEquals("50", request.url.queryParameter("limit"))
        assertNull(request.url.queryParameter("showRussianContent")) // candles have no such parameter
        assertEquals("Bearer tok", request.headers["Authorization"])
    }

    @Test
    fun `instrument requests send showRussianContent from the settings`() = runBlocking<Unit> {
        server.enqueue(json("rest/instruments"))
        server.enqueue(json("rest/instruments"))
        api.searchInstruments("btc", limit = 20)
        assertEquals("false", server.takeRequest().url.queryParameter("showRussianContent"))

        settings.setShowRussianContent(true)
        api.searchInstruments("btc")
        val second = server.takeRequest()
        assertEquals("/market/v1/instruments/search", second.url.encodedPath)
        assertEquals("true", second.url.queryParameter("showRussianContent"))
        assertEquals("btc", second.url.queryParameter("q"))
    }

    @Test
    fun `news lists are comma separated and empty ones are left out`() = runBlocking<Unit> {
        server.enqueue(json("rest/news"))
        api.news(symbols = listOf(Symbol("BINANCE:BTCUSDT"), Symbol("BYBIT:ETHUSDT")), languages = listOf("en", "uk"))
        val request = server.takeRequest()
        assertEquals("/workers/v1/news", request.url.encodedPath)
        assertEquals("BINANCE:BTCUSDT,BYBIT:ETHUSDT", request.url.queryParameter("symbols"))
        assertEquals("en,uk", request.url.queryParameter("languages"))
        assertNull(request.url.queryParameter("sources"))
    }

    @Test
    fun `no token means no Authorization header`() = runBlocking<Unit> {
        settings.setAccessToken("")
        server.enqueue(json("rest/instruments"))
        api.instruments(listOf(Symbol("BINANCE:BTCUSDT")))
        assertNull(server.takeRequest().headers["Authorization"])
    }

    @Test
    fun `an error body becomes an ApiException`() = runBlocking<Unit> {
        server.enqueue(json("rest/error", code = 400))
        val error = api.candles(Symbol("BINANCE:BTCUSDT"), Timeframe.H1).errorOrNull()
        assertIs<ApiException>(error)
        assertEquals(400, error.httpStatus)
    }

    @Test
    fun `a dead server is a failure and not a crash`() = runBlocking<Unit> {
        server.close()
        assertIs<Result.Failure>(api.candles(Symbol("BINANCE:BTCUSDT"), Timeframe.H1))
    }
}
