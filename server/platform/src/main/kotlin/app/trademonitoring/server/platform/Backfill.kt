package app.trademonitoring.server.platform

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.serialization.Serializable

/**
 * Backfill over the bus: a service that misses candles (history) publishes a [BackfillRequest] to
 * [Subjects.BACKFILL_REQUEST] and listens for the [BackfillReply] on [Subjects.backfillReply].
 * Market answers with closed candles from the exchange's REST API. These are internal events, so they live here
 * and not in `api-contract`.
 */
@Serializable
data class BackfillRequest(
    val requestId: String,
    val symbol: Symbol,
    val timeframe: Timeframe,
    /** Start of the range (inclusive) in UTC milliseconds; null means as far back as the exchange allows for [limit]. */
    val fromMs: Long? = null,
    /** End of the range (exclusive); null means up to now. */
    val toMs: Long? = null,
    val limit: Int = 500,
)

/** [candles] are closed, oldest first. [error] is set when the exchange is unknown, cannot backfill, or failed; then [candles] is empty. */
@Serializable
data class BackfillReply(
    val requestId: String,
    val candles: List<Candle> = emptyList(),
    val error: String? = null,
)
