package app.trademonitoring.contract

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlin.test.Test
import kotlin.test.assertEquals

class WsProtocolTest {
    @Test
    fun `subscribe message has stable wire format`() {
        val msg: ClientMessage = ClientMessage.Subscribe(listOf(Symbol("BINANCE:BTCUSDT")))
        val json = ContractJson.encodeToString(ClientMessage.serializer(), msg)
        assertEquals("""{"type":"subscribe","symbols":["BINANCE:BTCUSDT"],"timeframes":[]}""", json)
        assertEquals(msg, ContractJson.decodeFromString(ClientMessage.serializer(), json))
    }

    @Test
    fun `subscribe without timeframes still parses`() {
        val old = """{"type":"subscribe","symbols":["BINANCE:BTCUSDT"]}"""
        assertEquals(
            ClientMessage.Subscribe(listOf(Symbol("BINANCE:BTCUSDT"))),
            ContractJson.decodeFromString(ClientMessage.serializer(), old),
        )
    }

    @Test
    fun `candle subscription uses timeframe codes`() {
        val json = """{"type":"subscribe","symbols":["BYBIT:BTCUSDT"],"timeframes":["1m","1h"]}"""
        assertEquals(
            ClientMessage.Subscribe(listOf(Symbol("BYBIT:BTCUSDT")), listOf(Timeframe.M1, Timeframe.H1)),
            ContractJson.decodeFromString(ClientMessage.serializer(), json),
        )
    }

    @Test
    fun `tick update round trips`() {
        val msg: ServerMessage = ServerMessage.TickUpdate(Tick(Symbol("BYBIT:AAPLX"), 230.5, 1.0, 1_700_000_000_000))
        val json = ContractJson.encodeToString(ServerMessage.serializer(), msg)
        assertEquals(msg, ContractJson.decodeFromString(ServerMessage.serializer(), json))
    }
}
