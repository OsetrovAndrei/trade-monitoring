package app.trademonitoring.server.platform

import kotlinx.coroutines.flow.Flow

/** A bus message: a NATS-style subject (`md.binance.BTCUSDT.trade`) and a JSON payload. */
class BusMessage(val subject: String, val payload: ByteArray)

/**
 * The only way services exchange events.
 * In production it runs on NATS JetStream ([NatsEventBus]), in unit tests in memory ([InMemoryEventBus]).
 * Feature code doesn't know which implementation is underneath.
 */
interface EventBus : AutoCloseable {
    suspend fun publish(subject: String, payload: ByteArray)

    /** Subscribes by NATS pattern: `*` matches one token, `>` matches the rest of the subject. */
    fun subscribe(pattern: String): Flow<BusMessage>
}

/** Bus subjects, kept in one place so services agree on names. */
object Subjects {
    fun trade(exchange: String, ticker: String) = "md.${exchange.lowercase()}.$ticker.trade"
    fun candle(exchange: String, ticker: String, timeframe: String) = "md.${exchange.lowercase()}.$ticker.candle.$timeframe"
    const val ALL_TRADES = "md.*.*.trade"
    const val ALL_CANDLES = "md.*.*.candle.*"
    const val BACKFILL_REQUEST = "md.backfill.request"
    fun backfillReply(requestId: String) = "md.backfill.reply.$requestId"
    const val NEWS_INGESTED = "news.ingested"
    const val ALERT_TRIGGERED = "alerts.triggered"
}

/** Matches a subject against a NATS pattern. */
fun subjectMatches(pattern: String, subject: String): Boolean {
    val p = pattern.split('.')
    val s = subject.split('.')
    for (i in p.indices) {
        when {
            p[i] == ">" -> return s.size > i
            i >= s.size -> return false
            p[i] != "*" && p[i] != s[i] -> return false
        }
    }
    return p.size == s.size
}
