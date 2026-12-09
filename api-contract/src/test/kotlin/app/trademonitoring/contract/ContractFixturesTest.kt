package app.trademonitoring.contract

import app.trademonitoring.core.model.ContentOrigin
import app.trademonitoring.core.model.ContentPreferences
import app.trademonitoring.core.model.Symbol
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every fixture must decode and encode back to the same JSON, so the files are the wire format. */
class ContractFixturesTest {
    private fun tree(text: String): JsonElement = Json.parseToJsonElement(text)

    private fun <T> roundTrip(name: String, serializer: KSerializer<T>): T {
        val text = ContractFixtures.load(name)
        val value = ContractJson.decodeFromString(serializer, text)
        val encoded = ContractJson.encodeToString(serializer, value)
        assertEquals(tree(text), tree(encoded), "fixture $name is not canonical")
        return value
    }

    @Test
    fun `client ws fixtures round trip`() {
        ContractFixtures.WS_CLIENT.forEach { roundTrip(it, ClientMessage.serializer()) }
    }

    @Test
    fun `server ws fixtures round trip`() {
        ContractFixtures.WS_SERVER.forEach { roundTrip(it, ServerMessage.serializer()) }
    }

    @Test
    fun `every ws message type has a fixture`() {
        fun names(d: kotlinx.serialization.descriptors.SerialDescriptor) =
            d.elementDescriptors.last().elementNames.toSet()
        val client = ContractFixtures.WS_CLIENT.map { it.removePrefix("ws/") }.toSet()
        val server = ContractFixtures.WS_SERVER.map { it.removePrefix("ws/") }.toSet()
        assertEquals(client, names(ClientMessage.serializer().descriptor))
        assertEquals(server, names(ServerMessage.serializer().descriptor))
    }

    @Test
    fun `candle history fixtures round trip and page`() {
        val page = roundTrip("rest/candles", CandleHistoryResponse.serializer())
        assertEquals(listOf(1_700_000_000_000, 1_700_000_060_000), page.candles.map { it.openTimeMs })
        assertEquals(page.candles.first().openTimeMs, page.nextBeforeMs)
        assertEquals(null, roundTrip("rest/candles-last-page", CandleHistoryResponse.serializer()).nextBeforeMs)
    }

    @Test
    fun `instrument fixture links a tokenized stock to its stock`() {
        val items = roundTrip("rest/instruments", InstrumentSearchResponse.serializer()).items
        assertEquals(null, items.first { it.type == InstrumentType.CRYPTO }.underlying)
        assertEquals(Symbol("FINNHUB:AAPL"), items.first { it.type == InstrumentType.TOKENIZED_STOCK }.underlying)
    }

    @Test
    fun `news fixture carries a russian item that the toggle hides`() {
        val items = roundTrip("rest/news", NewsFeedResponse.serializer()).items
        val hidden = items.filterNot { ContentPreferences().allows(it.origin) }
        assertEquals(listOf(ContentOrigin.RU), hidden.map { it.origin })
        assertTrue(items.any { ContentPreferences(showRussianContent = true).allows(it.origin) && it.origin == ContentOrigin.RU })
        assertNotNull(items.first().summary)
    }

    @Test
    fun `error fixture round trips`() {
        roundTrip("rest/error", ApiError.serializer())
    }

    @Test
    fun `enum wire names are stable`() {
        assertEquals("\"tokenized_stock\"", ContractJson.encodeToString(InstrumentType.serializer(), InstrumentType.TOKENIZED_STOCK))
    }

    @Test
    fun `paths are prefixed and never overlap`() {
        val prefixes = listOf(ApiPaths.MARKET, ApiPaths.CORE, ApiPaths.ASSISTANT, ApiPaths.WORKERS)
        assertEquals(prefixes.size, prefixes.toSet().size)
        prefixes.forEach { assertTrue(it.startsWith("/") && !it.endsWith("/")) }
        assertEquals("/market/ws/v1/market", ApiPaths.marketPath(ApiPaths.WS_MARKET))
        assertEquals("/core/v1/candles", ApiPaths.corePath(ApiPaths.CANDLES))
        assertFalse(ApiPaths.Query.SHOW_RU.isBlank())
    }
}
