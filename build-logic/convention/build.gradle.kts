import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JvmVendorSpec

plugins {
    `kotlin-dsl`
}

group = "com.titan.buildlogic"

// The toolchain every module compiles against, read from the version catalog.
java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.jdk.get()))
        vendor.set(JvmVendorSpec::class.java.getField(libs.versions.jdkVendor.get()).get(null) as JvmVendorSpec)
    }
}

// The Gradle plugins the conventions apply.
dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.ksp.gradle.plugin)
    compileOnly(libs.hilt.gradle.plugin)
    compileOnly(libs.roborazzi.gradle.plugin)

    testImplementation(libs.junit)
}

// Deprecation is an error in the convention plugins too.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
        freeCompilerArgs.add("-Xwarning-level=DEPRECATION:error")
    }
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "titan.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "titan.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("androidHilt") {
            id = "titan.android.hilt"
            implementationClass = "AndroidHiltConventionPlugin"
        }
        register("androidFeature") {
            id = "titan.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("androidBenchmark") {
            id = "titan.android.benchmark"
            implementationClass = "AndroidBenchmarkConventionPlugin"
        }
        register("androidJacoco") {
            id = "titan.android.jacoco"
            implementationClass = "AndroidJacocoConventionPlugin"
        }
        register("jvmToolchain") {
            id = "titan.jvm.toolchain"
            implementationClass = "JvmToolchainConventionPlugin"
        }
        register("architecture") {
            id = "titan.architecture"
            implementationClass = "ArchitectureConventionPlugin"
        }
    }
}
