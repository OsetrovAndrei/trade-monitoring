package app.trademonitoring.server.instruments

import app.trademonitoring.server.exchange.InstrumentSource
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

private val log = KtorSimpleLogger("app.trademonitoring.server.instruments")

/**
 * Loads every source into [catalog] at once and again every [interval]. A source that fails (or answers with nothing)
 * keeps its previous list and is retried after [retryDelay], doubling up to [interval], so one venue's outage
 * never blocks the others or empties the catalog.
 */
class CatalogRefresher(
    private val sources: List<InstrumentSource>,
    private val catalog: InstrumentCatalog,
    private val interval: Duration = 1.days,
    private val retryDelay: Duration = 1.minutes,
) {
    suspend fun run() = coroutineScope {
        sources.forEach { source -> launch { refreshForever(source) } }
    }

    private suspend fun refreshForever(source: InstrumentSource) {
        var failures = 0
        while (true) {
            val ok = refreshOnce(source)
            failures = if (ok) 0 else failures + 1
            delay(if (ok) interval else minOf(retryDelay * (1 shl minOf(failures - 1, 16)), interval))
        }
    }

    /** One refresh of one source; false when it failed. */
    suspend fun refreshOnce(source: InstrumentSource): Boolean = try {
        val list = source.instruments()
        check(list.isNotEmpty()) { "empty instrument list" }
        catalog.replace(source.exchange, list)
        log.info("Catalog: ${source.exchange} loaded ${list.size} instruments")
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Catalog: ${source.exchange} refresh failed, keeping the old list: ${e.message}")
        false
    }
}
