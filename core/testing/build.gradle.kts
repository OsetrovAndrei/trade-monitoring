plugins {
    id("tm.android-library")
}

// Fakes for tests and previews. Never a dependency of `app` (0.1).
dependencies {
    api(project(":core:domain"))
    api(project(":core:network"))
    implementation(project(":core:common"))
    api(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
