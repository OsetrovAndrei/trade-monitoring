pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        if (providers.gradleProperty("tm.skipAndroid").orNull != "true") google()
        mavenCentral()
    }
}

// Build flags (pass with -P):
//   tm.skipAndroid=true  server and pure-Kotlin modules only. Never resolves AGP or Google Maven,
//                        so it works where dl.google.com or the Android SDK is unavailable (the cloud sandbox).
//   tm.excludeRu=true    drops the Russia-related modules (market:moex, server:exchange:moex), e.g. for a store build.
//   tm.jdk=NN            JDK for the toolchain (default 21), e.g. -Ptm.jdk=27 on a machine with a newer JDK only.
val skipAndroid = providers.gradleProperty("tm.skipAndroid").map { it.toBoolean() }.getOrElse(false)
val excludeRu = providers.gradleProperty("tm.excludeRu").map { it.toBoolean() }.getOrElse(false)

// AGP, Hilt and KSP must be on the root plugin classpath, otherwise Kotlin cannot see AGP classes
// (NoClassDefFound com/android/build/gradle/api/BaseVariant). Those plugins are declared in the
// default root script; a server-only build uses a root script without them.
if (!skipAndroid) settings.pluginManagement.includeBuild("build-logic-android")

rootProject.buildFileName = if (skipAndroid) "build.server.gradle.kts" else "build.gradle.kts"

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (!skipAndroid) google()
        mavenCentral()
    }
}

rootProject.name = "trade-monitoring"

// Shared modules. Pure Kotlin, no android.*, so they can move to KMP later (checked by Konsist).
include(":core:model")
include(":core:common")
include(":core:domain")
include(":api-contract")

// Server: shared platform and four services (option B from the plan).
include(":server:platform")
include(":server:service-market")
include(":server:service-core-api")
include(":server:service-assistant")
include(":server:service-workers")

// Exchange adapters: a shared core plus one module per exchange, so any of them can be dropped from the build.
include(":server:exchange:core")
include(":server:exchange:binance")
include(":server:exchange:bybit")
include(":server:exchange:replay")
include(":server:exchange:finnhub")
include(":server:exchange:kraken")

// Hosted modules: each runs inside a host service and is imported only by it (checked by Konsist).
include(":server:history") // host: service-core-api
include(":server:instruments") // host: service-market
include(":server:news") // host: service-workers

include(":tools:architecture-tests")
include(":tools:e2e")

if (!excludeRu) {
    include(":server:exchange:moex")
}

// Android client. Not included in a -Ptm.skipAndroid=true build.
if (!skipAndroid) {
    include(":app")
    include(":core:navigation")
    include(":core:designsystem")
    include(":core:ui")
    include(":core:charts")
    include(":core:network")
    include(":core:data")
    include(":core:database")
    include(":core:datastore")
    include(":core:testing")
    include(":feature:chart")
    include(":feature:workspace")
    include(":feature:search")
    include(":feature:watchlist")
    include(":feature:settings")
    include(":feature:news")
    if (!excludeRu) {
        include(":market:moex")
    }
}
