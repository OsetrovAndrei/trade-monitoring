package app.trademonitoring.core.ui

import androidx.compose.runtime.Immutable
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.flowOf

/**
 * A source of markers drawn on top of a chart, such as news events (`feature:news`, stream 3.2).
 * `feature:chart` draws the markers of every bound overlay and knows nothing about where they come from.
 *
 * Contribute it with `@Provides @IntoSet`. [UiContractsModule] declares the set, so it may be empty.
 */
interface ChartOverlay {
    /** Unique and stable, used as a key and to tell the sources apart. */
    val id: String

    /** Markers for [symbol] on charts of [timeframe]. Emits again whenever the markers change. */
    fun markers(symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>>
}

/** One marker on the time axis. The chart places it on the candle that contains [timeMs]. */
@Immutable
data class ChartMarker(
    /** Unique inside its overlay; [mergeMarkers] makes it unique across overlays. */
    val id: String,
    /** Epoch milliseconds, UTC. */
    val timeMs: Long,
    val tone: MarkerTone = MarkerTone.Neutral,
    /** A short text for the marker, already in the user's language. Null draws a plain dot. */
    val label: String? = null,
)

/** How the design system colors a marker. A tone, never a color: themes decide the actual color. */
enum class MarkerTone { Positive, Negative, Neutral }

/**
 * The markers of all [overlays] merged into one list, ordered by time. With no overlays it emits an empty list once.
 * Marker ids in the result are `overlayId:markerId`, unique across overlays, so they are safe as list or Compose keys.
 * An overlay that has not emitted yet counts as empty and one that fails stops contributing, so a slow or broken
 * source never blanks the markers of the others.
 */
fun mergeMarkers(overlays: Collection<ChartOverlay>, symbol: Symbol, timeframe: Timeframe): Flow<List<ChartMarker>> {
    if (overlays.isEmpty()) return flowOf(emptyList())
    val sources = overlays.map { overlay ->
        overlay.markers(symbol, timeframe)
            .map { list -> list.map { it.copy(id = "${overlay.id}:${it.id}") } }
            .catch { emit(emptyList()) }
            .onStart { emit(emptyList()) }
    }
    return combine(sources) { lists ->
        lists.asSequence().flatMap { it.asSequence() }.sortedBy { it.timeMs }.toList()
    }
}
