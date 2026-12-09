// Pure Kotlin, shared: no android.*, Ktor or server code (checked by Konsist).
plugins {
    id("tm.kotlin-jvm")
}

dependencies {
    api(libs.kotlinx.coroutines.core)
}
