plugins {
    id("tm.android-feature")
}

dependencies {
    implementation(project(":core:network")) // ServerProbe
    implementation(libs.androidx.appcompat) // per-app language below API 33
}
