plugins {
    id("tm.android-library")
}

dependencies {
    api(project(":core:domain"))
    implementation(project(":core:common"))
    api(project(":core:network")) // Candle (api-contract) and MarketApi appear in the signatures
    implementation(project(":core:database"))
    implementation(libs.androidx.room.runtime) // Room types appear through the DAOs

    testImplementation(project(":core:testing"))
    testImplementation(libs.kotlinx.coroutines.test)
}
