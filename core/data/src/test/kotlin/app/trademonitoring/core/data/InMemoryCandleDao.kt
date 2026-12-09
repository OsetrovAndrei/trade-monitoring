package app.trademonitoring.core.data

import app.trademonitoring.core.database.CandleDao
import app.trademonitoring.core.database.CandleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** A [CandleDao] on a map, with the same ordering and pruning rules as the SQL. */
class InMemoryCandleDao : CandleDao() {
    private val rows = MutableStateFlow<Map<Triple<String, String, Long>, CandleEntity>>(emptyMap())

    private fun series(symbol: String, timeframe: String) =
        rows.value.values.filter { it.symbol == symbol && it.timeframe == timeframe }

    override fun observeNewest(symbol: String, timeframe: String, limit: Int): Flow<List<CandleEntity>> =
        rows.map { series(symbol, timeframe).sortedByDescending { it.openTimeMs }.take(limit) }

    override suspend fun oldestOpenTime(symbol: String, timeframe: String): Long? =
        series(symbol, timeframe).minOfOrNull { it.openTimeMs }

    override suspend fun upsert(candles: List<CandleEntity>) {
        rows.value = rows.value + candles.associateBy { Triple(it.symbol, it.timeframe, it.openTimeMs) }
    }

    override suspend fun prune(symbol: String, timeframe: String, keep: Int) {
        val drop = series(symbol, timeframe).sortedByDescending { it.openTimeMs }.drop(keep)
            .map { Triple(it.symbol, it.timeframe, it.openTimeMs) }.toSet()
        rows.value = rows.value - drop
    }
}
