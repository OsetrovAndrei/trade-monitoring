plugins {
    id("tm.android-library")
}

dependencies {
    api(project(":core:domain"))
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(libs.androidx.room.runtime) // Room types appear through the DAOs
}
