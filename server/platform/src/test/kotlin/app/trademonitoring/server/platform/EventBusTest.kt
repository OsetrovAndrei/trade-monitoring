package app.trademonitoring.server.platform

import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.first as firstMatching
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EventBusTest {
    @Test
    fun `nats wildcards`() {
        assertTrue(subjectMatches("md.*.*.trade", "md.binance.BTCUSDT.trade"))
        assertFalse(subjectMatches("md.*.*.trade", "md.binance.BTCUSDT.candle.1m"))
        assertTrue(subjectMatches("md.binance.>", "md.binance.BTCUSDT.candle.1m"))
        assertFalse(subjectMatches("md.binance.>", "md.binance"))
        assertTrue(subjectMatches(Subjects.ALL_TRADES, Subjects.trade("BYBIT", "AAPLX")))
    }

    @Test
    fun `in-memory bus delivers only matching subjects`() = runTest {
        val bus = InMemoryEventBus()
        val received = async { bus.subscribe("md.bybit.>").first() }
        bus.subscriberCount.firstMatching { it > 0 }
        bus.publish("md.binance.BTCUSDT.trade", "a".encodeToByteArray())
        bus.publish("md.bybit.AAPLX.trade", "b".encodeToByteArray())
        assertEquals("md.bybit.AAPLX.trade", received.await().subject)
    }
}
