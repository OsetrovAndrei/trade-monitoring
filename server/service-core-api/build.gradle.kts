plugins {
    id("tm.ktor-service")
}

dependencies {

}

application {
    mainClass.set("app.trademonitoring.server.coreapi.CoreApiServiceKt")
}
