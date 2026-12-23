plugins {
    id("tm.ktor-service")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(project(":server:exchange:core"))
    // Every exchange module the build includes (the RU flag drops MOEX from the project list): adapters register
    // themselves through ServiceLoader, so a new exchange needs no edit here or in the code.
    rootProject.subprojects
        .filter { it.path.startsWith(":server:exchange:") && it.path != ":server:exchange:core" }
        .forEach { runtimeOnly(it) }
    // Hosted modules load through ServiceLoader too.
    runtimeOnly(project(":server:instruments"))
    implementation(libs.ktor.server.websockets)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.websockets)
    // The real adapters' providers, to check the wiring end to end.
    testImplementation(project(":server:exchange:binance"))
    testImplementation(project(":server:exchange:bybit"))
}

application {
    mainClass.set("app.trademonitoring.server.market.MarketServiceKt")
}
