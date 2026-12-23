package app.trademonitoring.server.exchange

import kotlin.test.Test
import kotlin.test.assertEquals

class RedactTest {
    @Test
    fun `API keys in URLs are hidden`() {
        assertEquals("wss://ws.example?token=***", redactSecrets("wss://ws.example?token=abc123"))
        assertEquals("failed [url=wss://ws.example?token=***] 401", redactSecrets("failed [url=wss://ws.example?token=abc123] 401"))
        assertEquals("a?apikey=***&x=1", redactSecrets("a?apikey=s3cr3t&x=1"))
    }
}

class StreamNamesTest {
    @Test
    fun `parallel streams get separate names and a released name is used again`() {
        val status = StreamStatusRegistry()
        assertEquals("bybit#0", status.claim("bybit#0"))
        assertEquals("bybit#0-2", status.claim("bybit#0"))
        status.release("bybit#0")
        assertEquals("bybit#0", status.claim("bybit#0"))
    }
}
