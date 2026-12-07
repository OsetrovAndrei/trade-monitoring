package app.trademonitoring.server.assistant

import app.trademonitoring.server.platform.InMemoryEventBus
import app.trademonitoring.server.platform.ServiceConfig
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertContains

class AssistantServiceTest {
    @Test
    fun `health endpoint answers`() = testApplication {
        application { assistantModule(ServiceConfig.fromEnv("assistant", 0, env = emptyMap()), InMemoryEventBus()) }
        assertContains(client.get("/health").bodyAsText(), "\"service\":\"assistant\"")
    }
}
