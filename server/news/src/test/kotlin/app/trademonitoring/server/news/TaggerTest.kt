package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.Symbol
import kotlin.test.Test
import kotlin.test.assertEquals

class TaggerTest {
    private fun tags(title: String, origin: ContentOrigin = ContentOrigin.GLOBAL) = tag(Article(title, null, "https://example.com", null), origin)

    @Test
    fun `assets are found by ticker and name in several languages`() {
        assertEquals(setOf("BTC", "ETH"), tags("Bitcoin and ETH climb").assets)
        assertEquals(setOf("BTC"), tags("Курс биткоина вырос").assets)
        assertEquals(setOf("BTC", "ETH"), tags("Біткоїн та ефіріум дорожчають").assets)
        assertEquals(setOf("AAPL", "NVDA"), tags("Apple buys Nvidia chips").assets)
        assertEquals(emptySet(), tags("A pineapple solves the metadata link").assets)
    }

    @Test
    fun `the origin is the source's, whatever the topic`() {
        listOf("Russia passes mining bill", "Санкции против России", "Gazprom shares fall", "Курс рубля упал").forEach {
            assertEquals(ContentOrigin.US, tags(it, ContentOrigin.US).origin, it)
        }
        assertEquals(ContentOrigin.RU, tags("Bitcoin up", ContentOrigin.RU).origin)
    }

    @Test
    fun `countries come from the text`() {
        assertEquals(listOf("US", "UA"), tags("SEC and Ukraine talk").countries)
    }

    @Test
    fun `a requested symbol means its asset`() {
        fun asset(symbol: String) = assetOf(Symbol(symbol))
        assertEquals("BTC", asset("BINANCE:BTCUSDT"))
        assertEquals("ETH", asset("BYBIT:ETHBTC"))
        assertEquals("AAPL", asset("BYBIT:AAPLXUSDT"))
        assertEquals("AAPL", asset("FINNHUB:AAPL"))
        assertEquals("AVAX", asset("BINANCE:AVAXUSDT"))
        assertEquals("DOT", asset("KRAKEN:DOTUSD"))
        assertEquals(Symbol("FINNHUB:AAPL"), symbolOf("AAPL"))
        assertEquals(Symbol("BINANCE:BTCUSDT"), symbolOf("BTC"))
    }
}
