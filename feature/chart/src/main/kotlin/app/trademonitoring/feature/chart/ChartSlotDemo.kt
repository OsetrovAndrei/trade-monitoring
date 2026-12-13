package app.trademonitoring.feature.chart

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.trademonitoring.core.designsystem.components.TmChip
import app.trademonitoring.core.designsystem.glass.glass
import app.trademonitoring.core.designsystem.theme.TmSpacing
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

/** Instruments the demo offers; the server address comes from the settings store, as in the app. */
private val DEMO_SYMBOLS = listOf("BINANCE:BTCUSDT", "BINANCE:ETHUSDT", "BYBIT:SOLUSDT", "BYBIT:NVDAXUSDT")

/**
 * The debug-menu demo of one chart slot against the configured server, before the grid (stream 2.2) shows slots:
 * live candles, scroll-back, chart types, indicators and the full-screen layout.
 */
@Composable
internal fun ChartSlotDemo(modifier: Modifier = Modifier) {
    var symbol by rememberSaveable { mutableStateOf(DEMO_SYMBOLS.first()) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TmSpacing.md)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(TmSpacing.xs)) {
            for (s in DEMO_SYMBOLS) TmChip(Symbol(s).ticker, selected = s == symbol, onClick = { symbol = s })
            TmChip(stringResource(R.string.chart_slot_fullscreen), selected = fullscreen, onClick = { fullscreen = !fullscreen })
        }
        // A grid slot is about a third of the tablet; full screen takes the rest of the demo.
        Box(if (fullscreen) Modifier.weight(1f).fillMaxWidth() else Modifier.weight(0.4f).fillMaxWidth().glass()) {
            StandaloneChartRoute(
                symbol = Symbol(symbol),
                initialTimeframe = Timeframe.M1,
                viewModelKey = "chart-demo",
                isFullscreen = fullscreen,
                onClose = { fullscreen = false },
            )
        }
        if (!fullscreen) Box(Modifier.weight(0.6f))
    }
}
