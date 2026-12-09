// Common settings for all JVM modules: Kotlin, JDK 21, JUnit 5.
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("org.jetbrains.kotlin.jvm")
}

val libs = the<VersionCatalogsExtension>().named("libs")

// JDK for compiling and running tests. 21 by default (as in CI and Docker);
// a local machine without 21 can pass e.g. -Ptm.jdk=25.
val jdkVersion = providers.gradleProperty("tm.jdk").map { it.toInt() }.getOrElse(21)

kotlin {
    jvmToolchain(jdkVersion)
    compilerOptions {
        allWarningsAsErrors.set(false)
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

dependencies {
    "testImplementation"(platform(libs.findLibrary("junit-bom").get()))
    "testImplementation"(libs.findLibrary("junit-jupiter").get())
    "testImplementation"(kotlin("test"))
    "testRuntimeOnly"(libs.findLibrary("junit-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
