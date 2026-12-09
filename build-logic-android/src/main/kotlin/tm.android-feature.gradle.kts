// A feature module: an Android library that may depend on core:* and api-contract, never on another feature
// (Konsist checks this). Features meet through core:ui contracts, core:data repositories and core:navigation keys.
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("tm.android-library")
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(project(":core:model"))
    "implementation"(project(":core:common"))
    "implementation"(project(":core:navigation"))
    "implementation"(project(":core:designsystem"))
    "implementation"(project(":core:ui"))
    "implementation"(project(":core:data"))
    "implementation"(project(":api-contract"))
    "implementation"(libs.findLibrary("androidx-lifecycle-runtime-compose").get())
    "implementation"(libs.findLibrary("androidx-lifecycle-viewmodel-compose").get())
    "implementation"(libs.findLibrary("androidx-hilt-lifecycle-viewmodel-compose").get())
    "testImplementation"(project(":core:testing"))
    "testImplementation"(libs.findLibrary("kotlinx-coroutines-test").get())
    "testImplementation"(libs.findLibrary("turbine").get())
}
