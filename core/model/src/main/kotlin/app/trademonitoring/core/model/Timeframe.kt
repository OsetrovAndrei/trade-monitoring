package app.trademonitoring.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Candle timeframe. [code] matches the JSON name and is used in bus subjects and URLs. */
@Serializable
enum class Timeframe(val code: String, val seconds: Long) {
    @SerialName("1m") M1("1m", 60),
    @SerialName("5m") M5("5m", 300),
    @SerialName("15m") M15("15m", 900),
    @SerialName("1h") H1("1h", 3_600),
    @SerialName("4h") H4("4h", 14_400),
    @SerialName("1d") D1("1d", 86_400),
    ;

    val millis: Long get() = seconds * 1_000

    /** Start of the candle that contains [timeMs] (UTC, aligned to the epoch). */
    fun bucketStart(timeMs: Long): Long = timeMs - Math.floorMod(timeMs, millis)

    companion object {
        fun fromCode(code: String): Timeframe? = entries.firstOrNull { it.code == code }
    }
}
