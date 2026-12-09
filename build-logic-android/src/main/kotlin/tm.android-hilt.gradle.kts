// Hilt with KSP. Apply after the Android plugin (tm.android-application / tm.android-library do).
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(libs.findLibrary("hilt-android").get())
    "ksp"(libs.findLibrary("hilt-compiler").get())
}

// Dagger/Hilt 2.61 reads Kotlin metadata with kotlin-metadata-jvm 2.4, which rejects classes compiled by Kotlin 2.5
// ("Provided Metadata instance has version 2.5.0"). Use the library that matches the compiler. Drop this once Hilt does.
val kotlinVersion = libs.findVersion("kotlin").get().requiredVersion
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion(kotlinVersion)
        }
    }
}
