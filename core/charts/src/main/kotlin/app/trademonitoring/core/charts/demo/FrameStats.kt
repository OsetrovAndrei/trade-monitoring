package app.trademonitoring.core.charts.demo

import android.os.Debug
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

/** Frame time (average, 95th percentile, worst of the last [WINDOW] frames) and the used Java + native heap, refreshed twice a second. A new [resetKey] starts the window over. */
@Composable
internal fun FrameStats(resetKey: Any, modifier: Modifier = Modifier) {
    var stats by remember { mutableStateOf(Stats(0.0, 0.0, 0.0, 0)) }
    LaunchedEffect(resetKey) {
        val times = DoubleArray(WINDOW)
        var count = 0
        var last = 0L
        var lastReport = 0L
        while (true) {
            val now = withFrameNanos { it }
            if (last != 0L) {
                times[count % WINDOW] = (now - last) / 1_000_000.0
                count++
            }
            last = now
            if (count > 0 && (now - lastReport) / 1_000_000 >= REPORT_EVERY_MS) {
                lastReport = now
                stats = summarize(times.copyOf(minOf(count, WINDOW)))
            }
        }
    }
    Text(
        stringResource(R.string.charts_demo_frame_stats, stats.avg, stats.p95, stats.max, stats.heapMb),
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier,
    )
}

private class Stats(val avg: Double, val p95: Double, val max: Double, val heapMb: Int)

private fun summarize(frames: DoubleArray): Stats {
    frames.sort()
    val runtime = Runtime.getRuntime()
    return Stats(
        avg = frames.average(),
        p95 = frames[((frames.size - 1) * 0.95).toInt()],
        max = frames.last(),
        heapMb = ((runtime.totalMemory() - runtime.freeMemory() + Debug.getNativeHeapAllocatedSize()) / (1024 * 1024)).toInt(),
    )
}
