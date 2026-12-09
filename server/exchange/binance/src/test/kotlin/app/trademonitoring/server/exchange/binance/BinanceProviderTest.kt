package app.trademonitoring.server.exchange.binance

import app.trademonitoring.server.exchange.loadExchangeProviders
import io.ktor.client.HttpClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BinanceProviderTest {
    private val http = HttpClient()

    @Test
    fun `is discovered through ServiceLoader`() {
        assertTrue(loadExchangeProviders().any { it is BinanceProvider })
    }

    @Test
    fun `defaults without settings`() {
        val feed = BinanceProvider().create(http, emptyMap())
        assertEquals(BinanceProvider.DEFAULT_SYMBOLS, feed.tickers)
        assertEquals("BINANCE", feed.adapter.exchange)
    }

    @Test
    fun `symbols are trimmed, uppercased and deduplicated, and empty means none`() {
        assertEquals(listOf("BTCUSDT", "ETHUSDT"), BinanceProvider().create(http, mapOf("BINANCE_SYMBOLS" to " btcusdt,ETHUSDT,,BTCUSDT")).tickers)
        assertTrue(BinanceProvider().create(http, mapOf("BINANCE_SYMBOLS" to "")).tickers.isEmpty())
    }
}
