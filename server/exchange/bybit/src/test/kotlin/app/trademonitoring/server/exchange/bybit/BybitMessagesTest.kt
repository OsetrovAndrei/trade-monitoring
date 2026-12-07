package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BybitMessagesTest {
    @Test
    fun `trade push yields one tick per trade`() {
        val text = """
            {"topic":"publicTrade.BTCUSDT","type":"snapshot","ts":1672304486868,"data":[
              {"T":1672304486865,"s":"BTCUSDT","S":"Buy","v":"0.001","p":"16578.50","L":"PlusTick","i":"a","BT":false},
              {"T":1672304486866,"s":"BTCUSDT","S":"Sell","v":"0.25","p":"16578.00","L":"MinusTick","i":"b","BT":false}
            ]}
        """.trimIndent()
        val btc = Symbol("BYBIT:BTCUSDT")
        assertEquals(
            listOf(Tick(btc, 16578.50, 0.001, 1672304486865), Tick(btc, 16578.00, 0.25, 1672304486866)),
            BybitMessages.parse(text),
        )
    }

    @Test
    fun `control messages yield nothing`() {
        assertTrue(BybitMessages.parse("""{"success":true,"ret_msg":"pong","conn_id":"x","op":"ping"}""").isEmpty())
        assertTrue(BybitMessages.parse("""{"success":true,"ret_msg":"","op":"subscribe","conn_id":"x"}""").isEmpty())
        assertTrue(BybitMessages.parse("""{"success":false,"ret_msg":"error:handler not found","op":"subscribe","conn_id":"x"}""").isEmpty())
    }

    @Test
    fun `subscriptions are split into batches of ten`() {
        val tickers = (1..25).map { "T${it}USDT" }
        val requests = BybitMessages.subscribeRequests(tickers)
        assertEquals(3, requests.size)
        val args = requests.map { Json.parseToJsonElement(it).jsonObject }.onEach {
            assertEquals("subscribe", it["op"]!!.jsonPrimitive.content)
        }.map { o -> o["args"]!!.jsonArray.map { it.jsonPrimitive.content } }
        assertTrue(args.all { it.size <= BybitMessages.MAX_ARGS_PER_SUBSCRIBE })
        assertEquals(tickers.map { "publicTrade.$it" }, args.flatten())
    }
}
