plugins {
    id("tm.android-library")
}

dependencies {
    // Only the debug-menu demo needs it: it registers a DebugDemo.
    implementation(project(":core:navigation"))
    // Only the 1.1 spike (VicoDemoScreen) uses it; drop it with the demo once the renderer is chosen.
    implementation(libs.vico.compose.m3)
}
