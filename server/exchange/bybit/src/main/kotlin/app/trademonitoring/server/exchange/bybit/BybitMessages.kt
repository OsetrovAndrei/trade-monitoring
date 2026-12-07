package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.slf4j.LoggerFactory

/** Разбор кадров публичного спотового потока Bybit v5 и сборка запросов подписки. */
object BybitMessages {
    private val log = LoggerFactory.getLogger(BybitMessages::class.java)

    /** Ограничение Bybit для спота: не больше 10 тем в одном запросе подписки. */
    const val MAX_ARGS_PER_SUBSCRIBE = 10

    fun topic(ticker: String) = "publicTrade.$ticker"

    @Serializable
    private data class TradePush(val topic: String, val data: List<Trade>)

    @Serializable
    private data class Trade(
        @SerialName("T") val timeMs: Long,
        @SerialName("s") val ticker: String,
        @SerialName("p") val price: String,
        @SerialName("v") val size: String,
    )

    /**
     * Сделки из кадра. Служебные ответы (pong, подтверждение подписки) дают пустой список;
     * неудачная подписка пишется в лог как предупреждение.
     */
    fun parse(text: String): List<Tick> {
        val obj = ExchangeJson.parseToJsonElement(text).jsonObject
        val topic = obj["topic"]?.jsonPrimitive?.contentOrNull
        if (topic == null) {
            logControl(obj)
            return emptyList()
        }
        if (!topic.startsWith("publicTrade.")) return emptyList()
        return ExchangeJson.decodeFromJsonElement(TradePush.serializer(), obj).data.map {
            Tick(Symbol.of("BYBIT", it.ticker), it.price.toDouble(), it.size.toDouble(), it.timeMs)
        }
    }

    private fun logControl(obj: JsonObject) {
        val success = obj["success"]?.jsonPrimitive?.booleanOrNull
        if (success == false) {
            log.warn(
                "Bybit rejected {}: {}",
                obj["op"]?.jsonPrimitive?.contentOrNull,
                obj["ret_msg"]?.jsonPrimitive?.contentOrNull,
            )
        }
    }

    /** Запросы подписки на сделки, пачками по [MAX_ARGS_PER_SUBSCRIBE] тем. */
    fun subscribeRequests(tickers: List<String>): List<String> =
        tickers.chunked(MAX_ARGS_PER_SUBSCRIBE).map { batch ->
            buildJsonObject {
                put("op", "subscribe")
                putJsonArray("args") { batch.forEach { add(topic(it)) } }
            }.toString()
        }

    const val PING = """{"op":"ping"}"""
}
