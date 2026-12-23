package app.trademonitoring.server.news

import app.trademonitoring.core.model.ContentOrigin
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

private const val FEED = """<?xml version="1.0" encoding="UTF-8"?>
<rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom"><channel><title>Feed</title><link>https://example.com</link>
<item>
  <title><![CDATA[Bitcoin &amp; Apple rally]]></title>
  <link><![CDATA[https://example.com/a?utm_source=rss&id=7#top]]></link>
  <pubDate>Tue, 22 Dec 2026 23:02:28 +0000</pubDate>
  <description><![CDATA[<p><img src="x.png"/>Prices&nbsp;rose &#8212; again.</p>]]></description>
</item>
<item><title>ISO date</title><link>https://example.com/b</link><pubDate>2026-09-23T01:52:26Z</pubDate></item>
<item><title>No link</title></item>
<item><title>Script link</title><link>javascript:alert(1)</link></item>
</channel></rss>"""

class RssTest {
    @Test
    fun `items are parsed into plain text with clean links`() {
        val items = parseRss(FEED.toByteArray())

        assertEquals(listOf("Bitcoin & Apple rally", "ISO date"), items.map { it.title })
        assertEquals("https://example.com/a?id=7", items[0].url)
        assertEquals("Prices rose — again.", items[0].summary)
        assertEquals(1_797_980_548_000, items[0].publishedAtMs)
        assertEquals(1_790_128_346_000, items[1].publishedAtMs)
        assertNull(items[1].summary)
    }

    @Test
    fun `dates with a zone name or without seconds are read`() {
        assertEquals(1_797_907_680_000, parseDate("Tue, 22 Dec 2026 02:48 GMT"))
        assertEquals(1_797_907_680_000, parseDate("Tue, 22 Dec 2026 02:48:00 +0000"))
    }

    @Test
    fun `control characters are dropped`() {
        assertEquals("ab", plainText("a&#0;b\u0000"))
    }

    @Test
    fun `a document with a doctype is refused`() {
        assertFails { parseRss("""<!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/passwd">]><rss><item><title>&x;</title></item></rss>""".toByteArray()) }
    }

    @Test
    fun `an error status is a failure, not an empty feed`() = runTest {
        val http = HttpClient(MockEngine { respond("", HttpStatusCode.Forbidden) })
        assertFailsWith<IllegalStateException> { RssSource("X", "https://example.com/rss", http, "en", ContentOrigin.GLOBAL).fetch() }
    }

    @Test
    fun `marketaux articles keep the stocks the app knows`() = runTest {
        val body = """{"data":[{"uuid":"1","title":"Chips","description":"d","url":"https://example.com/m","published_at":"2026-12-22T10:00:00.000000Z",
            "entities":[{"symbol":"NVDA"},{"symbol":"ZZZ"}]}]}"""
        val article = MarketauxSource("key", HttpClient(MockEngine { respond(body) })).fetch().single()

        assertEquals(setOf("NVDA"), article.assets)
        assertEquals(1_797_933_600_000, article.publishedAtMs)
    }
}
