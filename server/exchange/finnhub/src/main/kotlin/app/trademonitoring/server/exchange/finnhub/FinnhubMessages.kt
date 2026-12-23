package app.trademonitoring.server.exchange.finnhub

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.slf4j.LoggerFactory

/** Parsing of Finnhub trade WebSocket frames and building of subscribe requests. */
object FinnhubMessages {
    private val log = LoggerFactory.getLogger(FinnhubMessages::class.java)

    @Serializable
    private data class Push(val data: List<Trade> = emptyList())

    @Serializable
    private data class Trade(val s: String, val p: Double, val t: Long, val v: Double = 0.0)

    /** Trades from a frame `{"type":"trade","data":[{"s","p","t","v"}]}`; pings and errors give an empty list. */
    fun parse(text: String): List<Tick> {
        val obj = ExchangeJson.parseToJsonElement(text).jsonObject
        when (obj["type"]?.jsonPrimitive?.contentOrNull) {
            "trade" -> Unit
            "error" -> {
                log.warn("Finnhub error: {}", obj["msg"]?.jsonPrimitive?.contentOrNull)
                return emptyList()
            }
            else -> return emptyList()
        }
        return ExchangeJson.decodeFromJsonElement(Push.serializer(), obj).data.mapNotNull { trade ->
            val symbol = Symbol.parseOrNull("FINNHUB:${trade.s}") ?: return@mapNotNull null
            Tick(symbol, trade.p, trade.v, trade.t)
        }
    }

    fun subscribeRequest(ticker: String): String = buildJsonObject {
        put("type", "subscribe")
        put("symbol", ticker)
    }.toString()
}
