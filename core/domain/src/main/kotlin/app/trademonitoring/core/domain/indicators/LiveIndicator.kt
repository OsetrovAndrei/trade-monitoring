package app.trademonitoring.core.domain.indicators

/**
 * Keeps an indicator in step with a live candle stream.
 *
 * Feed every candle update through [onCandle]: an update with the same open time as the
 * last one replaces the forming bar (O(1), nothing is recomputed), a later open time
 * commits the previous bar and starts a new one. Out-of-order updates are ignored.
 */
class LiveIndicator<T>(private val indicator: Indicator<T>) {
    private val committed = ArrayList<T>()
    private var pendingTime = Long.MIN_VALUE
    private var pendingClose = 0.0
    private var hasPending = false
    private var latest: T? = null

    /** One value per candle seen so far, the last one being the forming bar. */
    val values: List<T>
        get() = latest?.let { committed + it } ?: committed

    fun onCandle(openTime: Long, close: Double): T? {
        if (hasPending && openTime < pendingTime) return null
        if (hasPending && openTime > pendingTime) committed += indicator.add(pendingClose)
        pendingTime = openTime
        pendingClose = close
        hasPending = true
        return indicator.preview(close).also { latest = it }
    }

    /** Seeds the series from history (closes in time order, [firstOpenTime] ascending). */
    fun load(openTimes: LongArray, closes: DoubleArray) {
        require(openTimes.size == closes.size) { "openTimes and closes differ in size" }
        for (i in openTimes.indices) onCandle(openTimes[i], closes[i])
    }
}
