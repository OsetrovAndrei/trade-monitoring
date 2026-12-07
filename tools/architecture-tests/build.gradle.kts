plugins {
    id("tm.kotlin-jvm")
}

dependencies {
    testImplementation(libs.konsist)
}

// Konsist читает исходники с диска: пусть тесты перезапускаются при их изменении.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree(rootDir) { include("**/src/main/**/*.kt"); exclude("**/build/**") })
    outputs.upToDateWhen { false }
}
