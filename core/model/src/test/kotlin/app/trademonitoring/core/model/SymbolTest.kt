package app.trademonitoring.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SymbolTest {
    @Test
    fun `splits exchange and ticker`() {
        val s = Symbol.of("binance", "BTCUSDT")
        assertEquals("BINANCE:BTCUSDT", s.value)
        assertEquals("BINANCE", s.exchange)
        assertEquals("BTCUSDT", s.ticker)
    }

    @Test
    fun `rejects malformed values`() {
        assertFailsWith<IllegalArgumentException> { Symbol("BTCUSDT") }
        assertNull(Symbol.parseOrNull("binance BTC"))
    }

    @Test
    fun `russian content is hidden by default`() {
        val prefs = ContentPreferences()
        assertFalse(prefs.allows(ContentOrigin.RU))
        assertTrue(prefs.allows(ContentOrigin.UA))
        assertTrue(ContentPreferences(showRussianContent = true).allows(ContentOrigin.RU))
    }
}
