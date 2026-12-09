package app.trademonitoring.server.instruments

import app.trademonitoring.contract.Instrument
import app.trademonitoring.core.model.ContentPreferences
import app.trademonitoring.core.model.Symbol

/**
 * The instrument catalog, kept in memory (the MVP has no database). Each venue's list is replaced as a whole,
 * so readers always see a complete snapshot of every venue.
 * Russian instruments are returned only when the caller's [ContentPreferences] allow them.
 */
class InstrumentCatalog {
    private class Snapshot(val byExchange: Map<String, List<Instrument>>) {
        val all: List<Instrument> = byExchange.values.flatten()
        val bySymbol: Map<Symbol, Instrument> = all.associateBy { it.symbol }
    }

    @Volatile
    private var snapshot = Snapshot(emptyMap())

    /** Swaps in a venue's list. [exchange] is upper case. */
    @Synchronized
    fun replace(exchange: String, instruments: List<Instrument>) {
        snapshot = Snapshot(snapshot.byExchange + (exchange.uppercase() to instruments))
    }

    val size: Int get() = snapshot.all.size

    fun get(symbols: Collection<Symbol>, prefs: ContentPreferences = ContentPreferences()): List<Instrument> {
        val index = snapshot.bySymbol
        return symbols.distinct().mapNotNull { index[it] }.filter { prefs.allows(it.origin) }
    }

    /**
     * Instruments whose ticker, base asset, name or underlying stock match [query], best match first:
     * exact ticker or asset, then prefix, then substring. Ties go to the more liquid quote (USDT first), then alphabetical.
     * A blank query matches nothing.
     */
    fun search(query: String, limit: Int, prefs: ContentPreferences = ContentPreferences()): List<Instrument> {
        val q = query.trim().lowercase().replace("/", "")
        if (q.isEmpty() || limit <= 0) return emptyList()
        return snapshot.all.asSequence()
            .filter { prefs.allows(it.origin) }
            .mapNotNull { inst -> score(inst, q)?.let { it to inst } }
            .sortedWith(compareBy<Pair<Int, Instrument>> { it.first }
                .thenBy { QUOTE_RANK[it.second.quoteAsset] ?: QUOTE_RANK.size }
                .thenBy { it.second.symbol.value })
            .take(limit)
            .map { it.second }
            .toList()
    }

    private fun score(inst: Instrument, q: String): Int? {
        val ticker = inst.symbol.ticker.lowercase()
        val base = inst.baseAsset.lowercase()
        val underlying = inst.underlying?.ticker?.lowercase()
        val name = inst.name.lowercase()
        return when {
            ticker == q || base == q -> 0
            underlying == q -> 1
            ticker.startsWith(q) || base.startsWith(q) -> 2
            name.startsWith(q) || name.split(' ').any { it.startsWith(q) } -> 3
            ticker.contains(q) || name.contains(q) -> 4
            else -> null
        }
    }

    private companion object {
        val QUOTE_RANK = listOf("USDT", "USDC", "USD", "BTC", "ETH").withIndex().associate { it.value to it.index }
    }
}
