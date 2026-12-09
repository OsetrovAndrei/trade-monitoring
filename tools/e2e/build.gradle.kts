plugins {
    id("tm.kotlin-jvm")
    application
}

dependencies {
    implementation(project(":server:exchange:core"))
    implementation(libs.ktor.client.cio)

    testImplementation(project(":server:service-market"))
    testImplementation(project(":server:platform"))
    testImplementation(project(":server:exchange:replay"))
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.websockets)
}

application {
    mainClass.set("app.trademonitoring.tools.e2e.E2eKt")
}
