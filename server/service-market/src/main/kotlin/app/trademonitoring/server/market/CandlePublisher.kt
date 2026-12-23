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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Reads trades from the bus, builds candles with [CandleAggregator] and publishes them to
 * `md.<exchange>.<ticker>.candle.<tf>`. Closed candles go out at once; open candles at most once per [flushEvery],
 * so a busy pair sends one update per second per timeframe instead of one per trade.
 * The bus is the only input, so this can move to its own process without changes.
 *
 * A candle nobody traded after closes by the clock, [closeGrace] after its end: the last trades take a moment to arrive,
 * and the clock of this machine may run ahead of the venue's. A trade of the next candle closes it sooner.
 *
 * A closed candle that may miss trades (the first one of a series) goes through [repair] first, after [repairDelay]:
 * the venue's own candle replaces it, and null drops it, so that history asks for it later.
 */
fun CoroutineScope.startCandlePublisher(
    bus: EventBus,
    aggregator: CandleAggregator = CandleAggregator(),
    flushEvery: Duration = 1.seconds,
    clock: () -> Long = System::currentTimeMillis,
    repair: suspend (Candle) -> Candle? = { it },
    repairDelay: Duration = 5.seconds,
    closeGrace: Duration = 3.seconds,
): Job = launch {
    fun publishClosed(candle: Candle) {
        val partial = aggregator.consumePartial(candle) // at once: forgetting the symbol drops the mark
        launch {
            if (partial) {
                delay(repairDelay) // the venue may still be adding the last trades
                repair(candle)?.let { bus.publishCandle(it) }
            } else {
                bus.publishCandle(candle)
            }
        }
    }
    launch {
        bus.subscribe(Subjects.ALL_TRADES)
            .mapNotNull { runCatching { ContractJson.decodeFromString(Tick.serializer(), it.payload.decodeToString()) }.getOrNull() }
            .collect { tick ->
                aggregator.onTick(tick).forEach { publishClosed(it) }
            }
    }
    while (isActive) {
        delay(flushEvery)
        aggregator.closeExpired(clock() - closeGrace.inWholeMilliseconds).forEach { publishClosed(it) }
        aggregator.drainUpdated().forEach { bus.publishCandle(it) }
    }
}

private suspend fun EventBus.publishCandle(candle: Candle) = publish(
    Subjects.candle(candle.symbol.exchange, candle.symbol.ticker, candle.timeframe.code),
    ContractJson.encodeToString(Candle.serializer(), candle).encodeToByteArray(),
)
