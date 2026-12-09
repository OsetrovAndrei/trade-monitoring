// Android library with Compose and Hilt. The namespace comes from the module path:
// :feature:chart -> app.trademonitoring.feature.chart
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("tm.android-hilt")
}

val libs = the<VersionCatalogsExtension>().named("libs")

// JDK for compiling and running tests: same -Ptm.jdk flag as tm.kotlin-jvm. Bytecode stays Java 17 for Android.
val jdkVersion = providers.gradleProperty("tm.jdk").map { it.toInt() }.getOrElse(21)

extensions.configure<LibraryExtension> {
    namespace = "app.trademonitoring." + project.path.removePrefix(":").replace(":", ".").replace("-", "")
    // Compose BOM 2026.12 requires SDK 37.1+.
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig { minSdk = 28 } // Android 9
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

extensions.configure<KotlinBaseExtension> { jvmToolchain(jdkVersion) }
tasks.withType<KotlinCompile>().configureEach { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }

dependencies {
    "implementation"(platform(libs.findLibrary("androidx-compose-bom").get()))
    "implementation"(libs.findLibrary("androidx-compose-material3").get())
    "implementation"(libs.findLibrary("androidx-compose-ui-tooling-preview").get())
    "testImplementation"(libs.findLibrary("junit4").get())
    "testImplementation"(libs.findLibrary("kotlin-test-junit").get())
}
