package app.trademonitoring.core.network

import app.trademonitoring.core.common.DefaultAppDispatchers
import app.trademonitoring.core.domain.settings.AppSettings
import app.trademonitoring.core.testing.FakeSettingsRepository
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class HttpServerProbeTest {
    private val server = MockWebServer()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun probe(url: String = server.url("/").toString().trimEnd('/'), token: String = "tok") = HttpServerProbe(
        OkHttpClient(),
        FakeSettingsRepository(AppSettings(serverUrl = url, accessToken = token)),
        DefaultAppDispatchers,
    )

    @Test
    fun `a healthy server is reachable, asked on the market health route with the token`() = runBlocking<Unit> {
        server.enqueue(MockResponse.Builder().code(200).body("OK").build())

        assertIs<ProbeResult.Reachable>(probe().check())

        val request = server.takeRequest()
        assertEquals("/market/health", request.url.encodedPath)
        assertEquals("Bearer tok", request.headers["Authorization"])
    }

    @Test
    fun `an error status is reported with its code`() = runBlocking<Unit> {
        server.enqueue(MockResponse.Builder().code(401).build())

        assertEquals(ProbeResult.HttpError(401), probe().check())
    }

    @Test
    fun `nothing listening and a token that cannot be sent are unreachable`() = runBlocking<Unit> {
        assertEquals(ProbeResult.Unreachable, probe(url = "http://localhost:1").check())
        assertEquals(ProbeResult.Unreachable, probe(token = "bad\ntoken").check())
    }
}
