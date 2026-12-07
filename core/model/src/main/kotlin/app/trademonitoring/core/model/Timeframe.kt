package app.trademonitoring.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class Timeframe(val seconds: Long) {
    @SerialName("1m") M1(60),
    @SerialName("5m") M5(300),
    @SerialName("15m") M15(900),
    @SerialName("1h") H1(3_600),
    @SerialName("4h") H4(14_400),
    @SerialName("1d") D1(86_400),
}
