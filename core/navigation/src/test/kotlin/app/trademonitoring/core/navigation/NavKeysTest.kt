package app.trademonitoring.core.navigation

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class NavKeysTest {
    @Test
    fun `keys with arguments survive a serialization round trip`() {
        val key = FullscreenChartKey("BINANCE:BTCUSDT")
        assertEquals(key, Json.decodeFromString(FullscreenChartKey.serializer(), Json.encodeToString(FullscreenChartKey.serializer(), key)))
    }

    @Test
    fun `objects survive a serialization round trip`() {
        assertEquals(SearchKey, Json.decodeFromString(SearchKey.serializer(), Json.encodeToString(SearchKey.serializer(), SearchKey)))
    }
}
