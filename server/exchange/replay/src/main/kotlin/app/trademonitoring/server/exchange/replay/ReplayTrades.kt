package app.trademonitoring.server.exchange.replay

import app.trademonitoring.contract.Tick
import app.trademonitoring.core.model.Symbol
import kotlin.random.Random

/** One trade of a recording: [offsetMs] is the time since the first trade of the recording. */
data class RecordedTrade(val offsetMs: Long, val ticker: String, val price: Double, val size: Double)

/**
 * Deterministic generated trades: a seeded random walk per ticker, one trade per ticker per step, round robin.
 * The same [seed] always gives the same prices and sizes; time advances by [stepMs] per round from [startMs].
 * The sequence never ends.
 */
fun generatedTrades(exchange: String, tickers: List<String>, seed: Long, startMs: Long, stepMs: Long): Sequence<Tick> {
    require(stepMs > 0) { "stepMs must be positive" }
    if (tickers.isEmpty()) return emptySequence()
    val rng = Random(seed)
    val prices = tickers.associateWithTo(HashMap()) { basePrice(it) }
    return generateSequence(0L) { it + 1 }.flatMap { round ->
        tickers.asSequence().map { ticker ->
            val next = prices.getValue(ticker) * (1.0 + (rng.nextDouble() - 0.5) * 0.002)
            prices[ticker] = next
            Tick(Symbol.of(exchange, ticker), round2(next), round2(0.01 + rng.nextDouble()), startMs + round * stepMs)
        }
    }
}

private fun round2(v: Double) = Math.round(v * 100.0) / 100.0

private fun basePrice(ticker: String) = when {
    ticker.startsWith("BTC") -> 90_000.0
    ticker.startsWith("ETH") -> 3_000.0
    else -> 100.0
}

/**
 * Reads a recording: one trade per line as `timeMs,ticker,price,size` (a header line, blank lines and `#` comments
 * are skipped). Lines must be in time order. Trades are returned with offsets from the first one.
 */
fun parseRecordedTrades(text: String): List<RecordedTrade> {
    val rows = text.lineSequence().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("timeMs") }
        .mapIndexed { i, line ->
            val p = line.split(',').map { it.trim() }
            require(p.size == 4) { "Recording line ${i + 1}: expected timeMs,ticker,price,size, got '$line'" }
            val time = requireNotNull(p[0].toLongOrNull()) { "Recording line ${i + 1}: bad time '${p[0]}'" }
            val price = requireNotNull(p[2].toDoubleOrNull()) { "Recording line ${i + 1}: bad price '${p[2]}'" }
            val size = requireNotNull(p[3].toDoubleOrNull()) { "Recording line ${i + 1}: bad size '${p[3]}'" }
            Triple(time, p[1].uppercase(), price to size)
        }.toList()
    require(rows.zipWithNext().all { (a, b) -> b.first >= a.first }) { "Recording is not in time order" }
    val first = rows.firstOrNull()?.first ?: return emptyList()
    return rows.map { RecordedTrade(it.first - first, it.second, it.third.first, it.third.second) }
}
