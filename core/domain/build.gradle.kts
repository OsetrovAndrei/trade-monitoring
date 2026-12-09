// Pure Kotlin, shared: no android.*, Ktor or server code (checked by Konsist).
plugins {
    id("tm.kotlin-shared")
}

dependencies {
    api(project(":core:model"))
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
