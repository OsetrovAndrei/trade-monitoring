plugins {
    id("tm.ktor-service")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(libs.ktor.server.websockets)
    testImplementation(libs.ktor.client.websockets)
}

application {
    mainClass.set("app.trademonitoring.server.market.MarketServiceKt")
}
