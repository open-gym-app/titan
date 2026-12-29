plugins {
    id("titan.android.library")
    id("titan.android.compose")
    id("titan.android.jacoco")

    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.titan.core.ui"
}

dependencies {
    api(project(":core:domain"))

    api(libs.androidx.lifecycle.viewmodel.savedstate)
    api(libs.kotlinx.serialization.json)

    implementation(libs.androidx.activity.compose)

    testImplementation(testFixtures(project(":core:domain")))
}
