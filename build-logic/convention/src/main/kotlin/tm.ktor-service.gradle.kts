// Сервис на Ktor: запускаемое приложение с Netty, JSON и общей платформой.
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("tm.kotlin-jvm")
    application
}

val libs = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(project(":server:platform"))
    "implementation"(project(":api-contract"))
    "implementation"(project(":core:model"))
    "implementation"(libs.findLibrary("ktor-server-netty").get())
    "implementation"(libs.findLibrary("logback-classic").get())
    "testImplementation"(libs.findLibrary("ktor-server-test-host").get())
    "testImplementation"(libs.findLibrary("kotlinx-coroutines-test").get())
}

application {
    applicationDefaultJvmArgs = listOf("-XX:+UseZGC", "-XX:MaxRAMPercentage=75")
}
