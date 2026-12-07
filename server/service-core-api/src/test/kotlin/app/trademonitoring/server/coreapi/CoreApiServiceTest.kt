package app.trademonitoring.server.coreapi

import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertContains

class CoreApiServiceTest {
    @Test
    fun `health endpoint answers`() = testApplication {
        application { coreapiModule(ServiceConfig.fromEnv("core-api", 0, env = emptyMap()), InMemoryEventBus()) }
        assertContains(client.get("/health").bodyAsText(), "\"service\":\"core-api\"")
    }
}
