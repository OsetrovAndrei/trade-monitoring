package app.trademonitoring.core.domain.settings

import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerUrlTest {
    @Test
    fun `empty host labels are refused and only visible ASCII makes a token`() {
        assertNull(normalizeServerUrl("http://a..b"))
        assertNull(normalizeServerUrl("..."))
        assertTrue(isValidAccessToken(""))
        assertTrue(isValidAccessToken("abc-123_.~+/="))
        assertFalse(isValidAccessToken("a b"))
        assertFalse(isValidAccessToken("a\u00A0b"))
        assertFalse(isValidAccessToken("токен"))
    }

    @Test
    fun `adds a scheme and drops trailing slashes`() {
        assertEquals("http://192.168.1.5:8080", normalizeServerUrl(" 192.168.1.5:8080/ "))
        assertEquals("https://tm.example.com", normalizeServerUrl("HTTPS://tm.example.com//"))
        assertEquals("https://tm.example.com/api", normalizeServerUrl("https://tm.example.com/api/"))
    }

    @Test
    fun `rejects bad addresses`() {
        assertNull(normalizeServerUrl(""))
        assertNull(normalizeServerUrl("   "))
        assertNull(normalizeServerUrl("ftp://host"))
        assertNull(normalizeServerUrl("http://host:99999"))
        assertNull(normalizeServerUrl("http://ho st"))
        assertNull(normalizeServerUrl("http://"))
    }

    @Test
    fun `websocket base follows the scheme`() {
        assertEquals("wss://tm.example.com", "https://tm.example.com".toWebSocketBase())
        assertEquals("ws://10.0.2.2:8080", "http://10.0.2.2:8080".toWebSocketBase())
    }

    @Test
    fun `defaults keep russian content off`() {
        assertEquals(false, AppSettings().showRussianContent)
        assertEquals("aurora", AppSettings().themeId)
        assertEquals(AppSettings.DEFAULT_SERVER_URL, normalizeServerUrl(AppSettings.DEFAULT_SERVER_URL))
    }
}
