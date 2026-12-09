package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BinanceMessagesTest {
    private val raw = """{"e":"aggTrade","E":1672515782136,"s":"BTCUSDT","a":12345,"p":"90123.45","q":"0.015","f":100,"l":105,"T":1672515782130,"m":true,"M":true}"""

    @Test
    fun `parses combined stream frame`() {
        val ticks = BinanceMessages.parse("""{"stream":"btcusdt@aggTrade","data":$raw}""")
        assertEquals(listOf(Tick(Symbol("BINANCE:BTCUSDT"), 90123.45, 0.015, 1672515782130)), ticks)
    }

    @Test
    fun `parses raw aggTrade`() {
        assertEquals(1, BinanceMessages.parse(raw).size)
    }

    @Test
    fun `ignores subscription responses and other events`() {
        assertTrue(BinanceMessages.parse("""{"result":null,"id":1}""").isEmpty())
        assertTrue(BinanceMessages.parse("""{"stream":"btcusdt@trade","data":{"e":"trade","s":"BTCUSDT","p":"1","q":"1","T":1}}""").isEmpty())
    }

    @Test
    fun `malformed json throws so the stream can log and skip it`() {
        assertFailsWith<Exception> { BinanceMessages.parse("not json") }
    }

    @Test
    fun `builds lowercase combined stream url`() {
        val adapter = BinanceAdapter(io.ktor.client.HttpClient(), baseUrl = "wss://x")
        assertEquals("wss://x/stream?streams=btcusdt@aggTrade/ethusdt@aggTrade", adapter.streamUrl(listOf("BTCUSDT", "ETHUSDT")))
    }
}
