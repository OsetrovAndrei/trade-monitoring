plugins {
    id("tm.ktor-service")
}

dependencies {
    // Hosted modules load through ServiceLoader.
    runtimeOnly(project(":server:history"))
}

application {
    mainClass.set("app.trademonitoring.server.coreapi.CoreApiServiceKt")
}
