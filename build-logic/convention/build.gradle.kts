
plugins {
    `kotlin-dsl`
}

// The Android convention plugins (src/android) need AGP from Google Maven, so they are compiled only
// when Android is built. A -Ptm.skipAndroid=true build never resolves AGP.
val skipAndroid = providers.gradleProperty("tm.skipAndroid").map { it.toBoolean() }.getOrElse(false)

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    if (!skipAndroid) {
        implementation(libs.android.gradle.plugin)
        implementation(libs.hilt.gradle.plugin)
        implementation(libs.ksp.gradle.plugin)
        implementation(libs.compose.compiler.gradle.plugin)
    }
}

if (!skipAndroid) {
    sourceSets.named("main") {
        kotlin.srcDir("src/android/kotlin")
    }
}
