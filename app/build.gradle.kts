import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries)
    id("titan.android.jacoco")
    id("titan.jvm.toolchain")
}

private val keystoreProperties = Properties().also { props ->
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(props::load)
}

private fun prop(envKey: String, fileKey: String): String? =
    (System.getenv(envKey) ?: keystoreProperties.getProperty(fileKey))?.takeIf { it.isNotEmpty() }

// The version, read from `-PreleaseVersion=1.2.3` or `-PreleaseVersion=1.2.3-rc.4`. `versionCode` is MAJOR * 1_000_000
// + MINOR * 10_000 + PATCH * 100 + N, where N is the release candidate number and 99 for the release itself.
private data class ReleaseVersion(val name: String, val code: Int)

private val releaseVersion: ReleaseVersion =
    (findProperty("releaseVersion") as String?)?.let { name ->
        val pattern = Regex("""(\d+)\.(\d+)\.(\d+)(?:-rc\.(\d+))?""")
        val match = requireNotNull(pattern.matchEntire(name)) {
            "releaseVersion must be MAJOR.MINOR.PATCH or MAJOR.MINOR.PATCH-rc.N, was '$name'"
        }
        val (major, minor, patch, rc) = match.destructured
        val candidate = rc.toIntOrNull() ?: 99
        val fitsCandidate = rc.isEmpty() || candidate in 1..98
        require(minor.toInt() < 100 && patch.toInt() < 100 && fitsCandidate) {
            "releaseVersion '$name' does not fit the versionCode scheme"
        }
        val code = major.toInt() * 1_000_000 + minor.toInt() * 10_000 + patch.toInt() * 100
        ReleaseVersion(name, code + candidate)
    } ?: ReleaseVersion("0.0.0-dev", 1)

android {
    namespace = "com.titan.app"

    // The same levels as build-logic's AndroidSdk.kt.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.titan.gym"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersion.code
        versionName = releaseVersion.name

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            storeFile = prop("KEYSTORE_PATH", "storeFile")?.let(::file)
            storePassword = prop("KEYSTORE_PASSWORD", "storePassword")
            keyAlias = prop("KEY_ALIAS", "keyAlias")
            keyPassword = prop("KEY_PASSWORD", "keyPassword")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // Builds the `en-XA` and `ar-XB` pseudolocales into the debug APK.
            isPseudoLocalesEnabled = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        create("staging") {
            initWith(getByName("release"))
            applicationIdSuffix = ".staging"
            versionNameSuffix = "-staging"
            matchingFallbacks += listOf("release")
        }

        create("benchmark") {
            initWith(getByName("release"))
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    // The languages the app ships in (docs/TRANSLATION.md).
    androidResources {
        // Keeps only these locales' resources out of every library the app packages.
        localeFilters += listOf("en", "fr", "es", "pt-rBR")
        // Writes the `<locale-config>` from the locales the resources carry.
        generateLocaleConfig = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true

            all { test ->
                // The repository root, for the tests that read or write the store listing's assets.
                test.jvmArgumentProviders += RepositoryRoot(rootProject.projectDir)
                test.inputs.files(rootProject.fileTree("tools/demo") { include("*.json") })
                    .withPropertyName("demoExports")
                    .withPathSensitivity(PathSensitivity.RELATIVE)
                // Set by `make demo-data` and `make store-screenshots` to write the store listing's assets.
                test.systemProperty(
                    "titan.storeAssets.record",
                    providers.gradleProperty("titan.storeAssets.record").getOrElse("false"),
                )
                test.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
            }
        }
    }

    lint {
        abortOnError = true
        lintConfig = rootProject.file("lint.xml")
        error += "HardcodedText"
        ignoreTestSources = true
    }
}

// The open source licences screen's data, generated into `R.raw.aboutlibraries`.
aboutLibraries {
    offlineMode = true
    collect {
        configPath.set(rootProject.layout.projectDirectory.dir("config/aboutlibraries"))
    }
    license {
        // A licence with no text file in the config folder fails the build.
        strictMode.set(com.mikepenz.aboutlibraries.plugin.StrictMode.FAIL)
        allowedLicenses.addAll("Apache-2.0", "BSD-3-Clause")
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(
        rootProject.layout.projectDirectory.file("config/compose/stability.conf"),
    )
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))

    implementation(project(":feature:onboarding"))
    implementation(project(":feature:home"))
    implementation(project(":feature:session"))
    implementation(project(":feature:history"))
    implementation(project(":feature:progression"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:titan"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    constraints { ksp(libs.kotlin.metadata.jvm) }

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)

    implementation(libs.androidx.profileinstaller)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)

    testImplementation(libs.hilt.android.testing)
    kspTest(libs.hilt.compiler)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

/** The repository root, handed to `:app`'s unit tests as `titan.rootDir`. */
class RepositoryRoot(
    @get:Internal val directory: File,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf("-Dtitan.rootDir=${directory.absolutePath}")
}
