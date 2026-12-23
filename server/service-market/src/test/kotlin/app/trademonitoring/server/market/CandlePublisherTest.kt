package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class CandlePublisherTest {
    @Test
    fun `publishes live and closed candles to candle subjects`() = runBlocking {
        val bus = InMemoryEventBus()
        val btc = Symbol("BYBIT:BTCUSDT")
        var now = 0L
        val job = startCandlePublisher(bus, CandleAggregator(listOf(Timeframe.M1)), flushEvery = 20.milliseconds, clock = { now }, repairDelay = Duration.ZERO, closeGrace = Duration.ZERO)
        bus.subscriberCount.first { it >= 1 }

        val received = async {
            bus.subscribe("md.bybit.BTCUSDT.candle.1m")
                .map { ContractJson.decodeFromString(Candle.serializer(), it.payload.decodeToString()) }
                .take(2).toList()
        }
        bus.subscriberCount.first { it >= 2 }

        bus.publish(Subjects.trade("BYBIT", "BTCUSDT"), ContractJson.encodeToString(Tick.serializer(), Tick(btc, 10.0, 1.0, 1_000)).encodeToByteArray())

        delay(100) // a few flushes: the open candle goes out once
        now = 60_000 // the minute is over: next flush closes it
        val candles = withTimeout(5.seconds) { received.await() }
        job.cancel()

        assertEquals(listOf(false, true), candles.map { it.closed })
        assertEquals(10.0, candles.last().close)
    }

    /** The last trade of a minute arrives after the minute ended by this machine's clock and must still count. */
    @Test
    fun `a trade that arrives within the grace gets into its candle`() = runBlocking {
        val bus = InMemoryEventBus()
        val btc = Symbol("BYBIT:BTCUSDT")
        var now = 59_000L
        val job = startCandlePublisher(
            bus, CandleAggregator(listOf(Timeframe.M1)), flushEvery = 20.milliseconds, clock = { now },
            repairDelay = Duration.ZERO, closeGrace = 3.seconds,
        )
        bus.subscriberCount.first { it >= 1 }
        val closed = async {
            bus.subscribe("md.bybit.BTCUSDT.candle.1m")
                .map { ContractJson.decodeFromString(Candle.serializer(), it.payload.decodeToString()) }
                .first { it.closed }
        }
        bus.subscriberCount.first { it >= 2 }
        suspend fun trade(price: Double, timeMs: Long) = bus.publish(
            Subjects.trade("BYBIT", "BTCUSDT"),
            ContractJson.encodeToString(Tick.serializer(), Tick(btc, price, 1.0, timeMs)).encodeToByteArray(),
        )

        trade(10.0, 1_000)
        now = 60_900
        delay(100) // a few flushes past the end of the minute
        trade(11.0, 59_990)
        delay(100)
        now = 63_000
        val candle = withTimeout(5.seconds) { closed.await() }
        job.cancel()

        assertEquals(11.0, candle.close)
        assertEquals(2.0, candle.volume)
    }
}
