package app.trademonitoring.server.history

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.ContractJson
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("CandleRecorder")

/** Writes every closed candle that market publishes on the bus into [store]. A failed write is logged and does not stop the recorder. */
fun CoroutineScope.startCandleRecorder(bus: EventBus, store: CandleStore): Job = launch {
    bus.subscribe(Subjects.ALL_CANDLES)
        .mapNotNull { runCatching { ContractJson.decodeFromString(Candle.serializer(), it.payload.decodeToString()) }.getOrNull() }
        .collect { candle ->
            if (!candle.closed) return@collect
            try {
                withContext(Dispatchers.IO) { store.upsert(listOf(candle)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("Could not store candle {} {} {}", candle.symbol, candle.timeframe, candle.openTimeMs, e)
            }
        }
}
