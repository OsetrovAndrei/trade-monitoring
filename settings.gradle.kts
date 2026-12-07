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

// Общие модули: чистый Kotlin, без android.*, чтобы их можно было перевести на KMP.
include(":core:model")
include(":api-contract")

// Сервер: общая платформа и четыре сервиса (вариант B из плана).
include(":server:platform")
include(":server:service-market")
include(":server:service-core-api")
include(":server:service-assistant")
include(":server:service-workers")

// Адаптеры бирж: общий каркас и по модулю на биржу, чтобы любую можно было выключить из сборки.
include(":server:exchange:core")
include(":server:exchange:binance")
include(":server:exchange:bybit")

include(":tools:architecture-tests")

// Android-приложение. -Ptm.skipAndroid=true собирает только серверную часть
// (например, там, где нет доступа к Google Maven или Android SDK).
if (!providers.gradleProperty("tm.skipAndroid").map { it.toBoolean() }.getOrElse(false)) {
    include(":app")
}
