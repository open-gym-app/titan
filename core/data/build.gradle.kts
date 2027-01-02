plugins {
    id("titan.android.library")
    id("titan.android.hilt")
    alias(libs.plugins.ksp)
    id("titan.android.jacoco")
}

android {
    namespace = "com.titan.core.data"

    buildTypes {
        // The variant `:app`'s `benchmark` build type resolves to; the only one that compiles `src/benchmark`.
        create("benchmark") {
            initWith(getByName("release"))
        }
    }

    sourceSets {
        // The exported Room schemas, and the fixtures shared with the benchmark variant.
        getByName("test") {
            assets.directories.add("$projectDir/schemas")
            kotlin.directories.add("src/fixtures/kotlin")
        }
        getByName("androidTest") {
            assets.directories.add("$projectDir/schemas")
        }
        getByName("benchmark") {
            kotlin.directories.add("src/fixtures/kotlin")
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// `make benchmark-history` runs without the coverage agent.
if (providers.environmentVariable("TITAN_BENCHMARK").isPresent) {
    tasks.withType<Test>().configureEach {
        extensions.configure<JacocoTaskExtension> { isEnabled = false }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(project(":core:domain"))

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.health.connect.client)
    constraints {
        // A Guava version whose dependencies are all under an accepted licence.
        implementation(libs.guava) {
            because("guava before 33.4.0 depends on the MIT-licensed checker-qual")
        }
    }

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.room.testing)
    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.turbine)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
