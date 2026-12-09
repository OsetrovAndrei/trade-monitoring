// Root script for builds that include Android (the default). Declaring the plugins here puts them on one
// classloader: AGP and the Kotlin plugin must load together (see settings.gradle.kts).
// Keep the Kotlin lines in sync with build.server.gradle.kts, which is used with -Ptm.skipAndroid=true.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
