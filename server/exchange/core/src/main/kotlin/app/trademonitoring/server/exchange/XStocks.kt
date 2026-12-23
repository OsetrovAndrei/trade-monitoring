package app.trademonitoring.server.exchange

/**
 * Stocks that venues list as tokens (xStocks): `AAPLx` tracks `AAPL`. Names are for the instrument catalog.
 * Extend the map when a venue lists a new one.
 */
object XStocks {
    val NAMES: Map<String, String> = mapOf(
        "AAPL" to "Apple", "TSLA" to "Tesla", "NVDA" to "NVIDIA", "MSFT" to "Microsoft", "GOOGL" to "Alphabet",
        "AMZN" to "Amazon", "META" to "Meta Platforms", "COIN" to "Coinbase", "HOOD" to "Robinhood",
        "MSTR" to "Strategy", "CRCL" to "Circle", "SPY" to "SPDR S&P 500 ETF", "QQQ" to "Invesco QQQ ETF",
        "NFLX" to "Netflix", "AMD" to "AMD", "AVGO" to "Broadcom", "PLTR" to "Palantir", "ORCL" to "Oracle",
        "JPM" to "JPMorgan Chase", "KO" to "Coca-Cola", "PEP" to "PepsiCo", "WMT" to "Walmart", "DIS" to "Disney",
        "BA" to "Boeing", "INTC" to "Intel", "ADBE" to "Adobe", "CRM" to "Salesforce", "UBER" to "Uber",
        "LLY" to "Eli Lilly", "UNH" to "UnitedHealth", "XOM" to "Exxon Mobil", "PFE" to "Pfizer", "JNJ" to "Johnson & Johnson",
        "GME" to "GameStop", "MCD" to "McDonald's", "NKE" to "Nike", "BAC" to "Bank of America", "GS" to "Goldman Sachs",
        "PYPL" to "PayPal", "TSM" to "TSMC", "ABBV" to "AbbVie", "CVX" to "Chevron",
    )
}
