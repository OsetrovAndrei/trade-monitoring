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
    fun `pure Kotlin shared modules stay free of android and server code`() {
        // Only these modules must stay portable. The other core:* modules are Android libraries and may use android.*.
        val pure = listOf("core.model", "core.common", "core.domain", "contract").map { "app.trademonitoring.$it" }
        Konsist.scopeFromProduction()
            .files
            .filter { f -> f.packagee?.name?.let { pkg -> pure.any { pkg == it || pkg.startsWith("$it.") } } == true }
            .assertFalse { file ->
                file.imports.any {
                    it.name.startsWith("android.") || it.name.startsWith("androidx.") ||
                        it.name.startsWith("io.ktor.") || it.name.startsWith("app.trademonitoring.server.")
                }
            }
    }

    @Test
    fun `exchange adapters know nothing about services or each other`() {
        val prefix = "app.trademonitoring.server.exchange"
        // The adapter module a name belongs to: null for the shared core (`server.exchange.Foo`) and anything else.
        fun adapterOf(name: String): String? {
            if (!name.startsWith("$prefix.")) return null
            val rest = name.removePrefix("$prefix.")
            val segment = rest.substringBefore('.')
            return segment.takeIf { it != rest && it.first().isLowerCase() }
        }
        Konsist.scopeFromProduction()
            .files
            .filter { it.packagee?.name?.let { pkg -> pkg == prefix || pkg.startsWith("$prefix.") } == true }
            .assertFalse { file ->
                val own = adapterOf(file.packagee?.name.orEmpty() + ".")
                file.imports.any { imp ->
                    services.any { imp.name.startsWith("app.trademonitoring.server.$it.") } ||
                        imp.name.startsWith("app.trademonitoring.server.platform.") ||
                        adapterOf(imp.name)?.let { it != own } == true
                }
            }
    }

    @Test
    fun `a hosted server module is imported only by its host service`() {
        // package under app.trademonitoring.server -> the packages allowed to import it (itself and the host).
        val hosted = mapOf(
            "history" to listOf("coreapi"),
            "instruments" to listOf("market"),
            "news" to listOf("workers"),
            "exchange" to listOf("market"),
        )
        hosted.forEach { (module, hosts) ->
            val allowed = (hosts + module).map { "app.trademonitoring.server.$it" }
            Konsist.scopeFromProduction()
                .files
                .filter { f -> f.packagee?.name?.let { pkg -> allowed.none { pkg == it || pkg.startsWith("$it.") } } == true }
                .assertFalse { file -> file.imports.any { it.name.startsWith("app.trademonitoring.server.$module.") } }
        }
    }

    @Test
    fun `feature modules never import each other`() {
        val features = listOf("chart", "workspace", "search", "watchlist", "settings", "news")
        features.forEach { self ->
            val others = features - self
            Konsist.scopeFromProduction()
                .files
                .filter { it.packagee?.name?.let { pkg -> pkg == "app.trademonitoring.feature.$self" || pkg.startsWith("app.trademonitoring.feature.$self.") } == true }
                .assertFalse { file -> file.imports.any { imp -> others.any { imp.name.startsWith("app.trademonitoring.feature.$it.") } } }
        }
    }

    @Test
    fun `only the app imports the Russia-related client module`() {
        // market:moex can be dropped with -Ptm.excludeRu=true, so nothing but the app may reference it.
        Konsist.scopeFromProduction()
            .files
            .filter { f ->
                f.packagee?.name?.let { it != "app.trademonitoring.market.moex" && !it.startsWith("app.trademonitoring.market.moex.") && !it.startsWith("app.trademonitoring.android") } == true
            }
            .assertFalse { file -> file.imports.any { it.name.startsWith("app.trademonitoring.market.moex.") } }
    }

    @Test
    fun `only the platform talks to NATS directly`() {
        Konsist.scopeFromProduction()
            .files
            .filter { it.packagee?.name?.startsWith("app.trademonitoring.server.platform") != true }
            .assertFalse { file -> file.imports.any { it.name.startsWith("io.nats.") } }
    }
}
