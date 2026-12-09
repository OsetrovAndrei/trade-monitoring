// Root script for -Ptm.skipAndroid=true builds: no AGP, Hilt or KSP, so nothing is resolved from Google Maven.
// Keep the Kotlin lines in sync with build.gradle.kts.
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
