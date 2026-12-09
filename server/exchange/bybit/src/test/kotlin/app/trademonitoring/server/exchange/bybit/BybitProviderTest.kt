package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.server.exchange.loadExchangeProviders
import io.ktor.client.HttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BybitProviderTest {
    private val http = HttpClient()

    @Test
    fun `is discovered through ServiceLoader`() {
        assertTrue(loadExchangeProviders().any { it is BybitProvider })
    }

    @Test
    fun `defaults without settings`() {
        assertEquals(BybitProvider.DEFAULT_SYMBOLS, BybitProvider().create(http, emptyMap()).tickers)
    }

    @Test
    fun `xStocks tickers come from BYBIT_SYMBOLS`() {
        val feed = BybitProvider().create(http, mapOf("BYBIT_SYMBOLS" to "btcusdt, AAPLXUSDT,,BTCUSDT"))
        assertEquals(listOf("BTCUSDT", "AAPLXUSDT"), feed.tickers)
    }
}
