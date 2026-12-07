// AGP and the Kotlin plugin must load in the same (root) classloader, otherwise
// Kotlin can't see AGP classes (NoClassDefFound com/android/build/gradle/api/BaseVariant).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
