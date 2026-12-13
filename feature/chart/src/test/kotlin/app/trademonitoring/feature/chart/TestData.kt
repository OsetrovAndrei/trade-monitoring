package app.trademonitoring.feature.chart

import app.trademonitoring.contract.Candle
import app.trademonitoring.core.model.Symbol
import app.trademonitoring.core.model.Timeframe

internal val BTC = Symbol("BINANCE:BTCUSDT")
internal val ETH = Symbol("BINANCE:ETHUSDT")
internal const val MINUTE = 60_000L

internal fun candle(
    minute: Long,
    close: Double = 100.0 + minute,
    closed: Boolean = true,
    symbol: Symbol = BTC,
    timeframe: Timeframe = Timeframe.M1,
) = Candle(symbol, timeframe, minute * timeframe.millis, close - 1, close + 1, close - 2, close, 10.0, closed)

internal fun candles(range: LongRange, symbol: Symbol = BTC) = range.map { candle(it, symbol = symbol) }
