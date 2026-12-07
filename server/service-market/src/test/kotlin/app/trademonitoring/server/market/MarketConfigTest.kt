package app.trademonitoring.server.market

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarketConfigTest {
    @Test
    fun `defaults stream both exchanges`() {
        val config = MarketConfig.fromEnv(emptyMap())
        assertEquals(setOf("binance", "bybit"), config.exchanges)
        assertEquals(MarketConfig.DEFAULT_BINANCE, config.binanceSymbols)
        assertEquals(MarketConfig.DEFAULT_BYBIT, config.bybitSymbols)
        assertNull(config.binanceUrl)
    }

    @Test
    fun `env overrides are trimmed, uppercased and deduplicated`() {
        val config = MarketConfig.fromEnv(
            mapOf(
                "EXCHANGES" to " Bybit ",
                "BYBIT_SYMBOLS" to "btcusdt, AAPLXUSDT,,BTCUSDT",
                "BYBIT_WS_URL" to "wss://stream-testnet.bybit.com/v5/public/spot",
            ),
        )
        assertEquals(setOf("bybit"), config.exchanges)
        assertEquals(listOf("BTCUSDT", "AAPLXUSDT"), config.bybitSymbols)
        assertEquals("wss://stream-testnet.bybit.com/v5/public/spot", config.bybitUrl)
    }

    @Test
    fun `empty EXCHANGES turns all exchanges off`() {
        assertTrue(MarketConfig.fromEnv(mapOf("EXCHANGES" to "")).exchanges.isEmpty())
    }
}
