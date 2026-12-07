package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Binance frame parsing. Pure functions, no network. */
object BinanceMessages {
    /**
     * A combined-stream frame (`{"stream":..,"data":{..}}`) or a raw aggTrade.
     * Subscription responses and other events give an empty list.
     * Malformed JSON throws: the stream logs it and skips the frame.
     */
    fun parse(text: String): List<Tick> {
        val root = ExchangeJson.parseToJsonElement(text).jsonObject
        val event = (root["data"] as? JsonObject) ?: root
        if (event["e"]?.jsonPrimitive?.content != "aggTrade") return emptyList()
        val trade = ExchangeJson.decodeFromJsonElement(AggTrade.serializer(), event)
        return listOf(Tick(Symbol.of("BINANCE", trade.symbol), trade.price.toDouble(), trade.quantity.toDouble(), trade.tradeTimeMs))
    }

    @Serializable
    private class AggTrade(
        @SerialName("s") val symbol: String,
        @SerialName("p") val price: String,
        @SerialName("q") val quantity: String,
        @SerialName("T") val tradeTimeMs: Long,
    )
}
