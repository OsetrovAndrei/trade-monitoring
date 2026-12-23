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
