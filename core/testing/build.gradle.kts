plugins {
    id("titan.android.library")
}

android {
    namespace = "com.titan.core.testing"
}

// Test support shared by every Compose module's test classpath.
dependencies {
    implementation(libs.junit)
    implementation(libs.kotlinx.coroutines.test)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui.test.junit4)
    implementation(libs.roborazzi)
    implementation(libs.roborazzi.compose)
    implementation(libs.roborazzi.compose.preview.scanner.support)
    implementation(libs.roborazzi.accessibility.check)
    implementation(libs.composable.preview.scanner)
}
