plugins {
    id("tm.android-library")
}

dependencies {
    // Binds the Aurora theme as the shell's ThemeWrapper (core:navigation declares the binding point).
    implementation(project(":core:navigation"))
    api(libs.haze)
    api(libs.haze.blur)
    implementation(libs.androidx.compose.foundation)

    testImplementation(libs.kotlinx.serialization.json)
}
