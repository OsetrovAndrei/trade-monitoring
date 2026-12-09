plugins {
    id("tm.ktor-service")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(project(":server:exchange:core"))
    implementation(project(":server:exchange:binance"))
    implementation(project(":server:exchange:bybit"))
    implementation(libs.ktor.server.websockets)
    testImplementation(libs.ktor.client.websockets)
}

application {
    mainClass.set("app.trademonitoring.server.market.MarketServiceKt")
}
