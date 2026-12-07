plugins {
    id("tm.kotlin-jvm")
}

dependencies {
    testImplementation(libs.konsist)
}

// Konsist reads sources from disk: rerun the tests when they change.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree(rootDir) { include("**/src/main/**/*.kt"); exclude("**/build/**") })
    outputs.upToDateWhen { false }
}
