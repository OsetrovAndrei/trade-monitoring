package app.trademonitoring.server.exchange.kraken

import app.trademonitoring.contract.Candle
import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory
import java.time.Instant

/** Parsing of Kraken spot WebSocket v2 frames and REST candles, and building of subscribe requests. */
object KrakenMessages {
    private val log = LoggerFactory.getLogger(KrakenMessages::class.java)

    @Serializable
    private data class Trade(val symbol: String, val price: Double, val qty: Double, val timestamp: String)

    /** Trades from a frame. Heartbeats, status, pong and subscribe replies give an empty list. */
    fun parse(text: String): List<Tick> {
        val obj = ExchangeJson.parseToJsonElement(text).jsonObject
        if (obj["channel"]?.jsonPrimitive?.contentOrNull != "trade") {
            logControl(obj)
            return emptyList()
        }
        // A snapshot repeats recent trades; counting them again would inflate the volume after every reconnect.
        if (obj["type"]?.jsonPrimitive?.contentOrNull != "update") return emptyList()
        return obj["data"]?.jsonArray.orEmpty().mapNotNull { element ->
            val trade = ExchangeJson.decodeFromJsonElement(Trade.serializer(), element)
            val ticker = KrakenSymbols.ticker(trade.symbol) ?: return@mapNotNull null
            Tick(Symbol.of("KRAKEN", ticker), trade.price, trade.qty, Instant.parse(trade.timestamp).toEpochMilli())
        }
    }

    private fun logControl(obj: JsonObject) {
        if (obj["success"]?.jsonPrimitive?.booleanOrNull == false) {
            log.warn("Kraken rejected {}: {}", obj["symbol"]?.jsonPrimitive?.contentOrNull, obj["error"]?.jsonPrimitive?.contentOrNull)
        }
    }

    fun subscribeRequest(pairs: List<String>): String = buildJsonObject {
        put("method", "subscribe")
        putJsonObject("params") {
            put("channel", "trade")
            putJsonArray("symbol") { pairs.forEach { add(it) } }
            put("snapshot", false)
        }
    }.toString()

    const val PING = """{"method":"ping"}"""

    /** Kraken's name of a candle interval: minutes. */
    fun interval(timeframe: Timeframe): Int = (timeframe.seconds / 60).toInt()

    /**
     * The body of `/0/public/OHLC`: `result` holds one array per pair of
     * `[time(s), open, high, low, close, vwap, volume, count]`, oldest first, plus `last`.
     * A non-empty `error` throws. Only candles that had closed by [nowMs] are returned.
     */
    fun parseCandles(text: String, symbol: Symbol, timeframe: Timeframe, nowMs: Long): List<Candle> {
        val root = ExchangeJson.parseToJsonElement(text).jsonObject
        val errors = root["error"]?.jsonArray.orEmpty()
        check(errors.isEmpty()) { "Kraken OHLC: ${errors.joinToString { it.jsonPrimitive.content }}" }
        val rows = root["result"]?.jsonObject?.values?.filterIsInstance<JsonArray>()?.firstOrNull() ?: return emptyList()
        return rows.map { it.jsonArray }
            .map { row ->
                Candle(
                    symbol, timeframe, row[0].jsonPrimitive.content.toLong() * 1_000,
                    row[1].jsonPrimitive.content.toDouble(), row[2].jsonPrimitive.content.toDouble(),
                    row[3].jsonPrimitive.content.toDouble(), row[4].jsonPrimitive.content.toDouble(),
                    row[6].jsonPrimitive.content.toDouble(), closed = true,
                )
            }
            .filter { it.openTimeMs + timeframe.millis <= nowMs }
            .sortedBy { it.openTimeMs }
    }
}
