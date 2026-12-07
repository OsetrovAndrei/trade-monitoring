package app.trademonitoring.server.exchange.binance

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.exchange.ExchangeJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Разбор кадров Binance. Чистые функции, без сети. */
object BinanceMessages {
    /**
     * Кадр комбинированного стрима (`{"stream":..,"data":{..}}`) или «сырой» aggTrade.
     * Ответы на подписку и другие события дают пустой список.
     * Битый JSON бросает исключение: поток его залогирует и пропустит кадр.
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
