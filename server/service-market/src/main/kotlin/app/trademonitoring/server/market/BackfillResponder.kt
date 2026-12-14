package app.trademonitoring.server.market

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.server.exchange.CandlesNotSupportedException
import app.trademonitoring.server.exchange.ExchangeAdapter
import app.trademonitoring.server.platform.BackfillReply
import app.trademonitoring.server.platform.BackfillRequest
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("BackfillResponder")

/** Max candles one backfill reply carries, whatever the request asks for. */
const val MAX_BACKFILL_CANDLES = 1_000

/**
 * Answers [BackfillRequest]s from the bus with closed candles from the exchange's REST API
 * (see [ExchangeAdapter.candles]). Every request gets exactly one reply, with an error text when it cannot be served.
 * Each request runs on its own coroutine, so a slow exchange does not hold up the others.
 */
fun CoroutineScope.startBackfillResponder(adapters: List<ExchangeAdapter>, bus: EventBus): Job = launch {
    val byExchange = adapters.associateBy { it.exchange.uppercase() }
    bus.subscribe(Subjects.BACKFILL_REQUEST)
        .mapNotNull { runCatching { ContractJson.decodeFromString(BackfillRequest.serializer(), it.payload.decodeToString()) }.getOrNull() }
        .collect { request ->
            launch {
                val reply = answer(request, byExchange[request.symbol.exchange.uppercase()])
                bus.publish(Subjects.backfillReply(request.requestId), ContractJson.encodeToString(BackfillReply.serializer(), reply).encodeToByteArray())
            }
        }
}

private suspend fun answer(request: BackfillRequest, adapter: ExchangeAdapter?): BackfillReply {
    if (adapter == null) return BackfillReply(request.requestId, error = "exchange ${request.symbol.exchange} is not running")
    val limit = request.limit.coerceIn(1, MAX_BACKFILL_CANDLES)
    return try {
        // Without an upper bound the venue's newest candle is still forming and is dropped below, so ask for one extra.
        val ask = if (request.toMs == null) limit + 1 else limit
        val candles = adapter.candles(request.symbol.ticker, request.timeframe, request.fromMs, request.toMs, ask)
            .filter { it.closed }
            .sortedBy { it.openTimeMs }
            .takeLast(limit)
        BackfillReply(request.requestId, candles)
    } catch (e: CandlesNotSupportedException) {
        BackfillReply(request.requestId, error = e.message)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("backfill {} failed: {}", request.symbol, e.toString())
        BackfillReply(request.requestId, error = "backfill failed: ${e.message ?: e::class.simpleName}")
    }
}
