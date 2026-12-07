// AGP и Kotlin-плагин должны грузиться в один classloader (корневой), иначе
// Kotlin не видит классы AGP (NoClassDefFound com/android/build/gradle/api/BaseVariant).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
