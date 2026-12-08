package app.trademonitoring.server.market

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.contract.Tick
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Reads trades from the bus, builds candles with [CandleAggregator] and publishes them to
 * `md.<exchange>.<ticker>.candle.<tf>`. Closed candles go out at once; open candles at most once per [flushEvery],
 * so a busy pair sends one update per second per timeframe instead of one per trade.
 * The bus is the only input, so this can move to its own process without changes.
 */
fun CoroutineScope.startCandlePublisher(
    bus: EventBus,
    aggregator: CandleAggregator = CandleAggregator(),
    flushEvery: Duration = 1.seconds,
    clock: () -> Long = System::currentTimeMillis,
): Job = launch {
    val lock = Mutex()
    launch {
        bus.subscribe(Subjects.ALL_TRADES)
            .mapNotNull { runCatching { ContractJson.decodeFromString(Tick.serializer(), it.payload.decodeToString()) }.getOrNull() }
            .collect { tick ->
                val closed = lock.withLock { aggregator.onTick(tick) }
                closed.forEach { bus.publishCandle(it) }
            }
    }
    while (isActive) {
        delay(flushEvery)
        val out = lock.withLock { aggregator.closeExpired(clock()) + aggregator.drainUpdated() }
        out.forEach { bus.publishCandle(it) }
    }
}

private suspend fun EventBus.publishCandle(candle: Candle) = publish(
    Subjects.candle(candle.symbol.exchange, candle.symbol.ticker, candle.timeframe.code),
    ContractJson.encodeToString(Candle.serializer(), candle).encodeToByteArray(),
)
