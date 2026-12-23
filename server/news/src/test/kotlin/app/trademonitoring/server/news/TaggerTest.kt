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
    fun `russian issuers are tagged RU from any source`() {
        assertEquals(ContentOrigin.RU, tags("Gazprom shares fall", ContentOrigin.US).origin)
        assertEquals(ContentOrigin.RU, tags("Акции Сбербанка на Мосбирже", ContentOrigin.UA).origin)
        assertEquals(ContentOrigin.UA, tags("НБУ оновив курс", ContentOrigin.UA).origin)
        assertEquals(ContentOrigin.US, tags("Rubber prices rise", ContentOrigin.US).origin)
    }

    @Test
    fun `banks, the central bank and the ruble count as russian`() {
        listOf(
            "Gazprombank hit by sanctions", "Санкции против Газпромбанка", "Газпромнефть", "VTB", "Сбер запустил",
            "Russia passes bill on illegal crypto mining", "Санкции против России", "Росія атакувала", "Ruble falls to a record low", "Курс рубля упал", "Bank of Russia allows crypto", "Центробанк России",
        ).forEach { assertEquals(ContentOrigin.RU, tags(it).origin, it) }
        listOf("Сберегательный счет", "Росте попит на росу").forEach { assertEquals(ContentOrigin.GLOBAL, tags(it).origin, it) }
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
