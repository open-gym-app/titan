import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.titan.buildlogic.AndroidSdk
import com.titan.buildlogic.WriteRobolectricConfig
import com.titan.buildlogic.library
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.project
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

/**
 * `titan.android.compose` — Compose for a library module: the compiler plugin, the `compose` build feature, and the
 * BOM-managed UI dependencies.
 */
class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("titan.android.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("io.github.takahirom.roborazzi")

            extensions.configure<LibraryExtension> {
                buildFeatures {
                    compose = true
                }

                testOptions {
                    unitTests {
                        isIncludeAndroidResources = true

                        all { test ->
                            test.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
                        }
                    }
                }
            }

            extensions.configure<LibraryAndroidComponentsExtension> {
                onVariants { variant ->
                    variant.hostTests.forEach { (name, hostTest) ->
                        val task = tasks.register<WriteRobolectricConfig>(
                            "write${variant.name.titleCase()}${name.titleCase()}RobolectricConfig",
                        ) { sdk.set(AndroidSdk.ROBOLECTRIC) }

                        hostTest.sources.resources?.addGeneratedSourceDirectory(
                            task,
                            WriteRobolectricConfig::outputDirectory,
                        )
                    }
                }
            }

            configureRoborazzi()
            configureComposeStability()
            configureComposeReports()

            dependencies {
                val bom = platform(library("androidx-compose-bom"))
                add("implementation", bom)
                add("implementation", library("androidx-compose-ui"))
                add("implementation", library("androidx-compose-ui-graphics"))
                add("implementation", library("androidx-compose-ui-tooling-preview"))
                add("implementation", library("androidx-material3"))
                add("implementation", library("androidx-material-icons-extended"))

                add("implementation", library("androidx-lifecycle-runtime-compose"))
                add("implementation", library("androidx-lifecycle-viewmodel-compose"))

                add("implementation", library("coil-compose"))

                add("debugImplementation", library("androidx-compose-ui-tooling"))

                add("testImplementation", platform(library("androidx-compose-bom")))
                add("testImplementation", library("androidx-compose-ui-test-junit4"))
                add("debugImplementation", library("androidx-compose-ui-test-manifest"))

                add("testImplementation", library("robolectric"))

                add("testImplementation", library("roborazzi"))
                add("testImplementation", library("roborazzi-compose"))
                add("testImplementation", library("roborazzi-junit-rule"))
                add("testImplementation", library("roborazzi-compose-preview-scanner-support"))
                add("testImplementation", library("composable-preview-scanner"))

                add("testImplementation", project(":core:testing"))
            }
        }
}

/** Points the Compose compiler at `config/compose/stability.conf`. */
private fun Project.configureComposeStability() =
    extensions.configure<ComposeCompilerGradlePluginExtension> {
        stabilityConfigurationFiles.add(
            rootProject.layout.projectDirectory.file("config/compose/stability.conf"),
        )
    }

/** The Compose compiler's own stability report, behind `-Ptitan.composeReports`. */
private fun Project.configureComposeReports() {
    if (!providers.gradleProperty(COMPOSE_REPORTS_PROPERTY).isPresent) return

    val destination = layout.buildDirectory.dir("compose-reports")
    extensions.configure<ComposeCompilerGradlePluginExtension> {
        reportsDestination.set(destination)
        metricsDestination.set(destination)
    }
}

private const val COMPOSE_REPORTS_PROPERTY = "titan.composeReports"

/**
 * Screenshot tests, as reference images committed under `src/test/screenshots` and compared by `verifyRoborazziDebug`.
 */
@OptIn(ExperimentalRoborazziApi::class)
private fun Project.configureRoborazzi() =
    extensions.configure<RoborazziExtension> {
        outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))

        compare {
            outputDir.set(layout.buildDirectory.dir("outputs/roborazzi"))
        }

        generateComposePreviewRobolectricTests {
            enable.set(true)
            packages.set(
                provider { listOfNotNull(extensions.getByType<LibraryExtension>().namespace) },
            )
            robolectricConfig.set(mapOf("sdk" to "[${AndroidSdk.ROBOLECTRIC}]"))

            testerQualifiedClassName.set("com.titan.core.testing.AccessibleComposePreviewTester")
        }
    }

private fun String.titleCase(): String = replaceFirstChar(Char::uppercaseChar)
