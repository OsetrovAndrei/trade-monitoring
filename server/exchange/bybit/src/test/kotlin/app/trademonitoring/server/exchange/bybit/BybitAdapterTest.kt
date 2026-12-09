package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import io.ktor.server.websocket.WebSockets as ServerWebSockets
import io.ktor.server.application.install

class BybitAdapterTest {
    @Test
    fun `adapter subscribes and emits ticks from a fake Bybit`() = testApplication {
        val subscribed = mutableListOf<String>()
        application {
            install(ServerWebSockets)
            routing {
                webSocket("/v5/public/spot") {
                    val request = Json.parseToJsonElement((incoming.receive() as Frame.Text).readText()).jsonObject
                    request["args"]!!.jsonArray.mapTo(subscribed) { it.jsonPrimitive.content }
                    send(Frame.Text("""{"success":true,"ret_msg":"","op":"subscribe","conn_id":"c1"}"""))
                    send(
                        Frame.Text(
                            """{"topic":"publicTrade.ETHUSDT","type":"snapshot","ts":2,"data":[
                                {"T":1,"s":"ETHUSDT","S":"Buy","v":"2","p":"3000.5","L":"PlusTick","i":"x","BT":false},
                                {"T":2,"s":"ETHUSDT","S":"Sell","v":"1","p":"3000.0","L":"MinusTick","i":"y","BT":false}]}""",
                        ),
                    )
                    for (frame in incoming) Unit
                }
            }
        }
        val client = createClient { install(WebSockets) }
        val adapter = BybitAdapter(client, url = "ws://localhost/v5/public/spot")

        val ticks = adapter.trades(listOf("ethusdt", "BTCUSDT")).take(2).toList()

        val eth = Symbol("BYBIT:ETHUSDT")
        assertEquals(listOf(Tick(eth, 3000.5, 2.0, 1), Tick(eth, 3000.0, 1.0, 2)), ticks)
        assertEquals(listOf("publicTrade.ETHUSDT", "publicTrade.BTCUSDT"), subscribed)
    }
}
