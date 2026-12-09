package app.trademonitoring.server.platform

import io.ktor.server.application.Application
import java.util.ServiceLoader

/** What a host service gives its hosted modules. */
class HostContext(val bus: EventBus, val env: Map<String, String>)

/**
 * A hosted module (`server:instruments`, `server:history`, `server:news`) plugs into its host service through this.
 * The module lists its implementation in `META-INF/services/app.trademonitoring.server.platform.HostedModule`;
 * the host installs every module it finds on its classpath, so adding one needs no edit in the service.
 * The service decides which modules it can see, and a module is told its host by [host].
 */
interface HostedModule {
    val name: String

    /** The service that hosts it: `market`, `core-api`, `workers`. A service installs only its own modules. */
    val host: String

    fun install(application: Application, context: HostContext)
}

fun Application.installHostedModules(host: String, context: HostContext, modules: List<HostedModule> = loadHostedModules()) {
    modules.filter { it.host == host }.forEach { it.install(this, context) }
}

fun loadHostedModules(): List<HostedModule> = ServiceLoader.load(HostedModule::class.java).toList()
