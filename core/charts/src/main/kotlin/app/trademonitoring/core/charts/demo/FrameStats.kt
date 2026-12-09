package app.trademonitoring.core.charts.demo

import android.os.Debug
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.trademonitoring.core.charts.R

private const val WINDOW = 120 // frames
private const val REPORT_EVERY_MS = 500L
private const val WARM_UP = 30 // frames after a reset that are not counted: the switch itself recomposes everything

/**
 * Frame time (average, 95th percentile, worst of the last [WINDOW] frames) and the used Java + native heap, refreshed
 * twice a second, plus where a tick goes: drawing one chart and updating the data of all of them. A new [resetKey]
 * starts over and skips the first [WARM_UP] frames.
 */
@Composable
internal fun FrameStats(resetKey: Any, modifier: Modifier = Modifier) {
    var stats by remember { mutableStateOf(Stats(0.0, 0.0, 0.0, 0, 0.0, 0.0)) }
    LaunchedEffect(resetKey) {
        val times = DoubleArray(WINDOW)
        var count = 0
        var last = 0L
        var lastReport = 0L
        var skipped = 0
        while (true) {
            val now = withFrameNanos { it }
            if (skipped < WARM_UP) {
                skipped++
                last = now
                DemoTimers.reset()
                continue
            }
            if (last != 0L) {
                times[count % WINDOW] = (now - last) / 1_000_000.0
                count++
            }
            last = now
            if (count > 0 && (now - lastReport) / 1_000_000 >= REPORT_EVERY_MS) {
                lastReport = now
                stats = summarize(times.copyOf(minOf(count, WINDOW)))
                DemoTimers.reset() // the work figures cover the last report interval
            }
        }
    }
    Column(modifier) {
        Text(
            stringResource(R.string.charts_demo_frame_stats, stats.avg, stats.p95, stats.max, stats.heapMb),
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            stringResource(R.string.charts_demo_work_stats, stats.drawMs, stats.tickMs),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

private class Stats(val avg: Double, val p95: Double, val max: Double, val heapMb: Int, val drawMs: Double, val tickMs: Double)

private fun summarize(frames: DoubleArray): Stats {
    frames.sort()
    val runtime = Runtime.getRuntime()
    return Stats(
        avg = frames.average(),
        p95 = frames[((frames.size - 1) * 0.95).toInt()],
        max = frames.last(),
        heapMb = ((runtime.totalMemory() - runtime.freeMemory() + Debug.getNativeHeapAllocatedSize()) / (1024 * 1024)).toInt(),
        drawMs = if (DemoTimers.draws > 0) DemoTimers.drawNanos / 1e6 / DemoTimers.draws else 0.0,
        tickMs = if (DemoTimers.ticks > 0) DemoTimers.tickNanos / 1e6 / DemoTimers.ticks else 0.0,
    )
}
