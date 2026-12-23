plugins {
    id("tm.android-feature")
}

dependencies {
    implementation(project(":core:charts"))
    implementation(libs.androidx.datastore.preferences) // per-slot chart type and indicators
}
