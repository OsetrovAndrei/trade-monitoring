package app.trademonitoring.contract

import app.trademonitoring.core.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class WsProtocolTest {
    @Test
    fun `subscribe message has stable wire format`() {
        val msg: ClientMessage = ClientMessage.Subscribe(listOf(Symbol("BINANCE:BTCUSDT")))
        val json = ContractJson.encodeToString(ClientMessage.serializer(), msg)
        assertEquals("""{"type":"subscribe","symbols":["BINANCE:BTCUSDT"]}""", json)
        assertEquals(msg, ContractJson.decodeFromString(ClientMessage.serializer(), json))
    }

    @Test
    fun `tick update round trips`() {
        val msg: ServerMessage = ServerMessage.TickUpdate(Tick(Symbol("BYBIT:AAPLX"), 230.5, 1.0, 1_700_000_000_000))
        val json = ContractJson.encodeToString(ServerMessage.serializer(), msg)
        assertEquals(msg, ContractJson.decodeFromString(ServerMessage.serializer(), json))
    }
}
