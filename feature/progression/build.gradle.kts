plugins {
    id("titan.android.feature")
}

android {
    namespace = "com.titan.feature.progression"
}

dependencies {
    implementation(libs.androidx.paging.compose)

    testImplementation(libs.androidx.paging.testing)
}

// One JVM per test class: Compose's Robolectric environment keeps state in JVM statics.
tasks.withType<Test>().configureEach {
    setForkEvery(1L)
}
