plugins {
    id("tm.kotlin-jvm")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":server:exchange:core"))

    testImplementation(libs.kotlinx.coroutines.test)
}
