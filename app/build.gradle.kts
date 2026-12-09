plugins {
    id("tm.android-application")
}

android {
    namespace = "app.trademonitoring.android"
    defaultConfig {
        versionCode = 1
        versionName = "0.1.0"
    }
}

// The app depends on every Android module it ships, so no feature ever edits this file:
// features add navigation entries, debug demos and bindings through Hilt from their own module.
dependencies {
    implementation(project(":core:model"))
    implementation(project(":api-contract"))
    implementation(project(":core:navigation"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:charts"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":feature:chart"))
    implementation(project(":feature:workspace"))
    implementation(project(":feature:search"))
    implementation(project(":feature:watchlist"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:news"))
    // Russia-related and separable: absent from the build with -Ptm.excludeRu=true.
    findProject(":market:moex")?.let { implementation(it) }

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat) // per-app languages below API 33
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
}
