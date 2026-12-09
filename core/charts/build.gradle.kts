plugins {
    id("tm.android-library")
}

dependencies {
    // Only the debug-menu demo needs it: it registers a DebugDemo.
    implementation(project(":core:navigation"))
}
