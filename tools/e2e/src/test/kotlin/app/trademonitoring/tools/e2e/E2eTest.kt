package app.trademonitoring.tools.e2e

import app.trademonitoring.core.model.Symbol
import app.trademonitoring.server.market.MarketConfig
import app.trademonitoring.server.market.createFeeds
import app.trademonitoring.server.market.marketModule
import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds

/** The same check CI runs against docker compose, here in one process: replay adapter, bus, candles, gateway. */
class E2eTest {
    @Test
    fun `replay trades reach a websocket client as ticks and closed candles`() = testApplication {
        val env = mapOf("EXCHANGES" to "replay", "REPLAY_INTERVAL_MS" to "5", "REPLAY_STEP_MS" to "10000")
        val marketConfig = MarketConfig.fromEnv(env)
        val feeds = createFeeds(marketConfig, HttpClient())
        application { marketModule(ServiceConfig.fromEnv("market", 0, env = emptyMap()), InMemoryEventBus(), feeds) }
        createClient { install(WebSockets) }.webSocket("/ws/v1/market") {
            expectTicksAndCandles(Symbol("REPLAY:BTCUSDT"), timeout = 30.seconds)
        }
    }
}
