// Pure-Kotlin modules shared with the Android client (core:model, core:common, core:domain, api-contract).
// Android modules compile to JVM 17 bytecode and cannot inline bytecode built for a higher target
// (INLINE_FROM_HIGHER_PLATFORM, e.g. `resultOf`), so these modules target 17 even though the server runs on 21.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("tm.kotlin-jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
