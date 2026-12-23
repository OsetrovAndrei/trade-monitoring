plugins {
    id("tm.ktor-service")
}

dependencies {
    // Hosted modules load through ServiceLoader.
    runtimeOnly(project(":server:news"))
}

application {
    mainClass.set("app.trademonitoring.server.workers.WorkersServiceKt")
}
