package app.trademonitoring.contract

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Protocol of the single WebSocket between the client and the market service.
 * The client subscribes only to symbols visible in its slots.
 */
@Serializable
sealed interface ClientMessage {
    /**
     * Ticks for [symbols]; with [timeframes], also live candles of those timeframes for every subscribed symbol.
     * Both lists add to what the connection already has. The forming candles of what was added follow the
     * [ServerMessage.Subscribed] answer at once, when the server has them, so a quiet symbol does not wait for a trade.
     */
    @Serializable
    @SerialName("subscribe")
    data class Subscribe(val symbols: List<Symbol>, val timeframes: List<Timeframe> = emptyList()) : ClientMessage

    @Serializable
    @SerialName("unsubscribe")
    data class Unsubscribe(val symbols: List<Symbol>, val timeframes: List<Timeframe> = emptyList()) : ClientMessage

    @Serializable
    @SerialName("ping")
    data object Ping : ClientMessage
}

@Serializable
sealed interface ServerMessage {
    @Serializable
    @SerialName("subscribed")
    data class Subscribed(val symbols: List<Symbol>, val timeframes: List<Timeframe> = emptyList()) : ServerMessage

    @Serializable
    @SerialName("tick")
    data class TickUpdate(val tick: Tick) : ServerMessage

    @Serializable
    @SerialName("candle")
    data class CandleUpdate(val candle: Candle) : ServerMessage

    @Serializable
    @SerialName("pong")
    data object Pong : ServerMessage

    @Serializable
    @SerialName("error")
    data class Error(val code: String, val message: String) : ServerMessage
}

/** Shared JSON settings for client and server. */
val ContractJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}
