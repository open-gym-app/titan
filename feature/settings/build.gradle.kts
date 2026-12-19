plugins {
    id("titan.android.feature")
}

android {
    namespace = "com.titan.feature.settings"
}

dependencies {
    implementation(libs.androidx.activity.compose)

    implementation(libs.aboutlibraries.compose.m3)

    implementation(libs.androidx.health.connect.client)
    constraints {
        // The same Guava floor as `:core:data`'s.
        implementation(libs.guava) {
            because("guava before 33.4.0 depends on the MIT-licensed checker-qual")
        }
    }
}
