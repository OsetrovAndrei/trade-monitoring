// Hosted module: runs inside its host service and is imported only by it (checked by Konsist).
plugins {
    id("tm.kotlin-jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":api-contract"))
    implementation(project(":server:platform"))

    testImplementation(libs.kotlinx.coroutines.test)
}
