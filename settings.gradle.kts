pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "trade-monitoring"

// Shared modules: pure Kotlin, no android.*, so they can move to KMP later.
include(":core:model")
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

include(":tools:architecture-tests")

// Android app. -Ptm.skipAndroid=true builds only the server side
// (e.g. where Google Maven or the Android SDK is unavailable).
if (!providers.gradleProperty("tm.skipAndroid").map { it.toBoolean() }.getOrElse(false)) {
    include(":app")
}
