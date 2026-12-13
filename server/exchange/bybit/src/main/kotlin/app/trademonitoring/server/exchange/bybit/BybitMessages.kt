package app.trademonitoring.server.exchange.bybit

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.slf4j.LoggerFactory

/** Parsing of Bybit v5 public spot frames and building of subscribe requests. */
object BybitMessages {
    private val log = LoggerFactory.getLogger(BybitMessages::class.java)

    /** Bybit's name of a kline interval: minutes as a number, `D` for a day. */
    fun interval(timeframe: Timeframe): String = when (timeframe) {
        Timeframe.M1 -> "1"
        Timeframe.M5 -> "5"
        Timeframe.M15 -> "15"
        Timeframe.H1 -> "60"
        Timeframe.H4 -> "240"
        Timeframe.D1 -> "D"
    }

    /**
     * The body of `/v5/market/kline`: `result.list` of `[start, open, high, low, close, volume, turnover]`, newest first.
     * A non-zero `retCode` throws. Only candles that had closed by [nowMs] are returned, oldest first.
     */
    fun parseKlines(text: String, symbol: Symbol, timeframe: Timeframe, nowMs: Long): List<Candle> {
        val root = ExchangeJson.parseToJsonElement(text).jsonObject
        val code = root["retCode"]?.jsonPrimitive?.intOrNull
        check(code == 0) { "Bybit kline retCode=$code ${root["retMsg"]?.jsonPrimitive?.contentOrNull}" }
        val rows = root["result"]?.jsonObject?.get("list")?.jsonArray ?: return emptyList()
        return rows.map { it.jsonArray }
            .map { row ->
                Candle(
                    symbol, timeframe, row[0].jsonPrimitive.content.toLong(),
                    row[1].jsonPrimitive.content.toDouble(), row[2].jsonPrimitive.content.toDouble(),
                    row[3].jsonPrimitive.content.toDouble(), row[4].jsonPrimitive.content.toDouble(),
                    row[5].jsonPrimitive.content.toDouble(), closed = true,
                )
            }
            .filter { it.openTimeMs + timeframe.millis <= nowMs }
            .sortedBy { it.openTimeMs }
    }

    /** Bybit spot limit: at most 10 topics in one subscribe request. */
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
     * Trades from a frame. Control replies (pong, subscribe ack) give an empty list;
     * a failed subscription is logged as a warning.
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

    /** Trade subscribe requests, in batches of [MAX_ARGS_PER_SUBSCRIBE] topics. */
    fun subscribeRequests(tickers: List<String>): List<String> =
        tickers.chunked(MAX_ARGS_PER_SUBSCRIBE).map { batch ->
            buildJsonObject {
                put("op", "subscribe")
                putJsonArray("args") { batch.forEach { add(topic(it)) } }
            }.toString()
        }

    const val PING = """{"op":"ping"}"""
}
