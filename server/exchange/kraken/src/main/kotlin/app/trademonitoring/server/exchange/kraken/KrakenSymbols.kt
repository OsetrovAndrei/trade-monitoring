package app.trademonitoring.server.exchange.kraken

/**
 * Kraken names an xStock pair `AAPLx/USD`; a [app.trademonitoring.core.model.Symbol] ticker takes no slash, and settings
 * are upper-cased, so ours is `AAPLXUSD`. This adapter serves xStocks only, whose base asset always ends in a lower-case
 * `x`, so the Kraken name is rebuilt without asking Kraken.
 */
object KrakenSymbols {
    private val QUOTES = listOf("USDT", "USDC", "USDG", "USD", "EUR", "GBP")

    /** `AAPLx/USD` to `AAPLXUSD`; null for anything that is not an xStock pair. */
    fun ticker(pair: String): String? {
        val parts = pair.split('/')
        if (parts.size != 2 || !parts[0].endsWith("x", ignoreCase = true)) return null
        return (parts[0] + parts[1]).uppercase()
    }

    /**
     * `AAPLXUSD` to `AAPLx/USD`; null when the ticker is not an xStock pair the adapter can serve.
     * Regional listings such as `AIR.FRx` are not: a dot would split the bus subject of the ticker.
     */
    fun pair(ticker: String): String? {
        val upper = ticker.trim().uppercase()
        if ('.' in upper) return null
        val quote = QUOTES.firstOrNull { upper.endsWith(it) } ?: return null
        val base = upper.removeSuffix(quote)
        if (base.length < 2 || !base.endsWith('X')) return null
        return "${base.dropLast(1)}x/$quote"
    }
}
