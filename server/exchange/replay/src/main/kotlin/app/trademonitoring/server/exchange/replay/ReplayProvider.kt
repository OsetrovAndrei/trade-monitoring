package app.trademonitoring.server.exchange.replay

import app.trademonitoring.server.exchange.ExchangeFeed
import app.trademonitoring.server.exchange.ExchangeProvider
import app.trademonitoring.server.exchange.parseTickers
import io.ktor.client.HttpClient
import java.io.File

/**
 * Registers the replay exchange (`EXCHANGES=replay`). Off unless asked for. Settings:
 * `REPLAY_SYMBOLS` (default [DEFAULT_SYMBOLS]), `REPLAY_FILE` (a recording, see [parseRecordedTrades]; without it
 * trades are generated), `REPLAY_SEED`, `REPLAY_INTERVAL_MS` and `REPLAY_STEP_MS` (generated trades),
 * `REPLAY_SPEED` (recorded trades, 2 plays twice as fast).
 */
class ReplayProvider : ExchangeProvider {
    override val name = "replay"

    override fun create(http: HttpClient, env: Map<String, String>): ExchangeFeed {
        val recording = env["REPLAY_FILE"]?.takeIf { it.isNotBlank() }?.let { parseRecordedTrades(File(it).readText()) }
        val adapter = ReplayAdapter(
            recording = recording,
            seed = env["REPLAY_SEED"]?.toLongOrNull() ?: 42,
            intervalMs = env["REPLAY_INTERVAL_MS"]?.toLongOrNull() ?: 250,
            stepMs = env["REPLAY_STEP_MS"]?.toLongOrNull() ?: 1_000,
            timeScale = env["REPLAY_SPEED"]?.toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0,
        )
        val tickers = env["REPLAY_SYMBOLS"]?.let(::parseTickers)
            ?: recording?.map { it.ticker }?.distinct()
            ?: DEFAULT_SYMBOLS
        return ExchangeFeed(adapter, tickers)
    }

    companion object {
        val DEFAULT_SYMBOLS = listOf("BTCUSDT", "ETHUSDT")
    }
}
