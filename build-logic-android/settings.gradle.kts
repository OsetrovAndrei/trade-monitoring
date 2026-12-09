// Android convention plugins. Included only when Android is built (see the root settings.gradle.kts),
// so a -Ptm.skipAndroid=true build never resolves AGP or Google Maven.
dependencyResolutionManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}
rootProject.name = "build-logic-android"
