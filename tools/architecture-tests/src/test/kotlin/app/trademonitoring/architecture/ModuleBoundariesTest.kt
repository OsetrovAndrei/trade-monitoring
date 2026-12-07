package app.trademonitoring.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

/**
 * Module boundaries are checked on every build, not just promised.
 * If this fails, code is starting to entangle, and untangling it later will be expensive.
 */
class ModuleBoundariesTest {
    private val services = listOf("market", "coreapi", "assistant", "workers")

    @Test
    fun `services do not import each other`() {
        services.forEach { self ->
            val others = services - self
            Konsist.scopeFromProduction()
                .files
                .filter { it.packagee?.name?.startsWith("app.trademonitoring.server.$self") == true }
                .assertFalse { file ->
                    file.imports.any { imp -> others.any { imp.name.startsWith("app.trademonitoring.server.$it.") } }
                }
        }
    }

    @Test
    fun `shared modules stay free of android and server code`() {
        Konsist.scopeFromProduction()
            .files
            .filter { f -> f.packagee?.name?.let { it.startsWith("app.trademonitoring.core") || it.startsWith("app.trademonitoring.contract") } == true }
            .assertFalse { file ->
                file.imports.any { it.name.startsWith("android.") || it.name.startsWith("io.ktor.") || it.name.startsWith("app.trademonitoring.server.") }
            }
    }

    @Test
    fun `exchange adapters know nothing about services or each other`() {
        val exchanges = listOf("binance", "bybit")
        Konsist.scopeFromProduction()
            .files
            .filter { it.packagee?.name?.startsWith("app.trademonitoring.server.exchange") == true }
            .assertFalse { file ->
                val pkg = file.packagee?.name.orEmpty()
                val own = exchanges.firstOrNull { pkg.startsWith("app.trademonitoring.server.exchange.$it") }
                file.imports.any { imp ->
                    services.any { imp.name.startsWith("app.trademonitoring.server.$it.") } ||
                        imp.name.startsWith("app.trademonitoring.server.platform.") ||
                        exchanges.filter { it != own }.any { imp.name.startsWith("app.trademonitoring.server.exchange.$it.") }
                }
            }
    }

    @Test
    fun `only the platform talks to NATS directly`() {
        Konsist.scopeFromProduction()
            .files
            .filter { it.packagee?.name?.startsWith("app.trademonitoring.server.platform") != true }
            .assertFalse { file -> file.imports.any { it.name.startsWith("io.nats.") } }
    }
}
