plugins {
    id("tm.kotlin-jvm")
    `java-test-fixtures`
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":api-contract"))
    api(libs.kotlinx.coroutines.core)
    api(libs.ktor.server.core)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.jnats)
    implementation(libs.logback.classic)
    api(libs.hikari) // createDataSource returns a HikariDataSource
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(libs.kotlinx.coroutines.test)
}

// Test helper for every module with a database: a real PostgreSQL + TimescaleDB in Docker (skipped when Docker is absent).
dependencies {
    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesApi(libs.testcontainers.junit.jupiter)
    testFixturesImplementation(libs.hikari)
    testFixturesImplementation(libs.flyway.core)
    testFixturesImplementation(libs.flyway.postgresql)
    testFixturesImplementation(platform(libs.junit.bom))
    testFixturesImplementation(libs.junit.jupiter)
    testFixturesRuntimeOnly(libs.postgresql)
    testImplementation(testFixtures(project(":server:platform")))
}
