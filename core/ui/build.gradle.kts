plugins {
    id("tm.android-library")
}

// Cross-feature contracts. They speak in core:model types and Flows only, so no feature depends on another one.
dependencies {
    api(project(":core:model"))
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
