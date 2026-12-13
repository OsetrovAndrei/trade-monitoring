package app.trademonitoring.server.history

import app.trademonitoring.contract.ContractJson
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.platform.BackfillReply
import app.trademonitoring.server.platform.BackfillRequest
import app.trademonitoring.server.platform.EventBus
import app.trademonitoring.server.platform.Subjects
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Asks market for closed candles the history does not have. */
fun interface BackfillClient {
    /** Closed candles of [symbol] in `[fromMs, toMs)`, newest [limit] of them; null when nobody answered in time. */
    suspend fun fetch(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): BackfillReply?
}

/**
 * [BackfillClient] over the bus ([Subjects.BACKFILL_REQUEST] and the per-request reply subject). A subscription may
 * start a moment after we publish, so the request is repeated every [resendEvery] until a reply comes or [timeout] runs out;
 * a repeated request only makes market fetch the same candles again, and recording them twice is harmless.
 */
class BusBackfillClient(
    private val bus: EventBus,
    private val timeout: Duration = 10.seconds,
    private val resendEvery: Duration = 1.5.seconds,
) : BackfillClient {
    override suspend fun fetch(symbol: Symbol, timeframe: Timeframe, fromMs: Long?, toMs: Long?, limit: Int): BackfillReply? {
        val request = BackfillRequest(UUID.randomUUID().toString(), symbol, timeframe, fromMs, toMs, limit)
        val payload = ContractJson.encodeToString(BackfillRequest.serializer(), request).encodeToByteArray()
        return coroutineScope {
            val reply = async(start = CoroutineStart.UNDISPATCHED) { bus.subscribe(Subjects.backfillReply(request.requestId)).first() }
            val sender = launch {
                while (true) {
                    bus.publish(Subjects.BACKFILL_REQUEST, payload)
                    delay(resendEvery)
                }
            }
            val message = withTimeoutOrNull(timeout) { reply.await() }
            sender.cancel()
            reply.cancel()
            message?.let { ContractJson.decodeFromString(BackfillReply.serializer(), it.payload.decodeToString()) }
        }
    }
}
