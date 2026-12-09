// Same flags as the root settings.gradle.kts: with -Ptm.skipAndroid=true nothing Android is resolved.
val skipAndroid = providers.gradleProperty("tm.skipAndroid").map { it.toBoolean() }.getOrElse(false)

dependencyResolutionManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        if (!skipAndroid) google()
    }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}
rootProject.name = "build-logic"
include(":convention")
