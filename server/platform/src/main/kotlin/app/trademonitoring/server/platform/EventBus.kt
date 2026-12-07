package app.trademonitoring.server.platform

import kotlinx.coroutines.flow.Flow

/** Сообщение шины: тема в стиле NATS (`md.binance.BTCUSDT.trade`) и полезная нагрузка в JSON. */
class BusMessage(val subject: String, val payload: ByteArray)

/**
 * Единственный способ, которым сервисы обмениваются событиями.
 * В проде реализация на NATS JetStream ([NatsEventBus]), в юнит-тестах в памяти ([InMemoryEventBus]).
 * Код функций не знает, какая реализация под ним.
 */
interface EventBus : AutoCloseable {
    suspend fun publish(subject: String, payload: ByteArray)

    /** Подписка по шаблону NATS: `*` заменяет один токен, `>` хвост темы. */
    fun subscribe(pattern: String): Flow<BusMessage>
}

/** Темы шины. Держим их в одном месте, чтобы сервисы не расходились в названиях. */
object Subjects {
    fun trade(exchange: String, ticker: String) = "md.${exchange.lowercase()}.$ticker.trade"
    fun candle(exchange: String, ticker: String, timeframe: String) = "md.${exchange.lowercase()}.$ticker.candle.$timeframe"
    const val ALL_TRADES = "md.*.*.trade"
    const val NEWS_INGESTED = "news.ingested"
    const val ALERT_TRIGGERED = "alerts.triggered"
}

/** Проверка темы по шаблону NATS. */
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
