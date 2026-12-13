package app.trademonitoring.server.history

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.BackfillReply
import app.trademonitoring.server.platform.BackfillRequest
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

class BusBackfillClientTest {
    private val btc = Symbol("BINANCE:BTCUSDT")

    @Test
    fun `gets the reply that a responder publishes`() = runBlocking {
        val bus = InMemoryEventBus()
        val responder = launch {
            bus.subscribe(Subjects.BACKFILL_REQUEST).collect { msg ->
                val req = ContractJson.decodeFromString(BackfillRequest.serializer(), msg.payload.decodeToString())
                val candle = Candle(req.symbol, req.timeframe, 0, 1.0, 2.0, 0.5, 1.5, 1.0, true)
                bus.publish(Subjects.backfillReply(req.requestId), ContractJson.encodeToString(BackfillReply.serializer(), BackfillReply(req.requestId, listOf(candle))).encodeToByteArray())
            }
        }
        val reply = BusBackfillClient(bus, timeout = 5_000.milliseconds, resendEvery = 50.milliseconds).fetch(btc, Timeframe.M1, null, null, 10)
        responder.cancel()
        assertEquals(1, reply?.candles?.size)
    }

    @Test
    fun `gives up when nobody answers`() = runBlocking {
        val reply = BusBackfillClient(InMemoryEventBus(), timeout = 200.milliseconds, resendEvery = 50.milliseconds).fetch(btc, Timeframe.M1, null, null, 10)
        assertNull(reply)
    }
}
