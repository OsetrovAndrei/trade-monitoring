package app.trademonitoring.server.history

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe
import java.sql.Timestamp
import javax.sql.DataSource

/** Closed candles of every symbol and timeframe. Implementations block: call them from `Dispatchers.IO`. */
interface CandleStore {
    /** Stores closed candles; an already known one (same symbol, timeframe and open time) is overwritten. Open candles are ignored. */
    fun upsert(candles: List<Candle>)

    /** Up to [limit] newest candles that opened before [beforeMs] (all when null), oldest first. */
    fun page(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int): List<Candle>
}

/** [CandleStore] over the `core.candles` hypertable. */
class JdbcCandleStore(private val dataSource: DataSource) : CandleStore {
    override fun upsert(candles: List<Candle>) {
        val closed = candles.filter { it.closed }
        if (closed.isEmpty()) return
        dataSource.connection.use { c ->
            c.prepareStatement(UPSERT).use { st ->
                for (k in closed) {
                    st.setString(1, k.symbol.value)
                    st.setString(2, k.timeframe.code)
                    st.setTimestamp(3, Timestamp(k.openTimeMs))
                    st.setDouble(4, k.open)
                    st.setDouble(5, k.high)
                    st.setDouble(6, k.low)
                    st.setDouble(7, k.close)
                    st.setDouble(8, k.volume)
                    st.addBatch()
                }
                st.executeBatch()
            }
        }
    }

    override fun page(symbol: Symbol, timeframe: Timeframe, beforeMs: Long?, limit: Int): List<Candle> =
        dataSource.connection.use { c ->
            c.prepareStatement(PAGE).use { st ->
                st.setString(1, symbol.value)
                st.setString(2, timeframe.code)
                st.setTimestamp(3, beforeMs?.let { Timestamp(it) } ?: Timestamp(Long.MAX_VALUE / 1_000_000))
                st.setInt(4, limit)
                st.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            add(Candle(symbol, timeframe, rs.getTimestamp("open_time").time, rs.getDouble("open"), rs.getDouble("high"), rs.getDouble("low"), rs.getDouble("close"), rs.getDouble("volume"), closed = true))
                        }
                    }.reversed()
                }
            }
        }

    private companion object {
        const val UPSERT = """
            INSERT INTO candles (symbol, timeframe, open_time, open, high, low, close, volume) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (symbol, timeframe, open_time)
            DO UPDATE SET open = EXCLUDED.open, high = EXCLUDED.high, low = EXCLUDED.low, close = EXCLUDED.close, volume = EXCLUDED.volume"""
        const val PAGE = """
            SELECT open_time, open, high, low, close, volume FROM candles
            WHERE symbol = ? AND timeframe = ? AND open_time < ? ORDER BY open_time DESC LIMIT ?"""
    }
}
