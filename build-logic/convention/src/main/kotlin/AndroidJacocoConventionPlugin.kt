import com.titan.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * `titan.android.jacoco` — JaCoCo coverage for the `debug` unit tests of an Android module (`:app`, `:core:data`,
 * `:core:ui`).
 */
class AndroidJacocoConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("jacoco")

            extensions.configure<JacocoPluginExtension> {
                toolVersion = libs.findVersion("jacoco").get().requiredVersion
            }

            tasks.withType<Test>().configureEach {
                configure<JacocoTaskExtension> {
                    isIncludeNoLocationClasses = true
                    excludes = listOf("jdk.internal.*")
                }
            }

            afterEvaluate {
                val test = tasks.named<Test>("testDebugUnitTest")

                val compileKotlin = tasks.named<KotlinCompile>("compileDebugKotlin")

                val reportTask = tasks.register<JacocoReport>("jacocoDebugUnitTestReport") {
                    group = "verification"
                    description = "Generates a JaCoCo coverage report for the debug unit tests."
                    dependsOn(test)
                    reports {
                        xml.required.set(true)
                        html.required.set(true)
                        csv.required.set(false)
                    }
                    sourceDirectories.setFrom(files("src/main/kotlin", "src/main/java"))
                    classDirectories.setFrom(
                        compileKotlin.flatMap { it.destinationDirectory }.map { dir ->
                            fileTree(dir) { exclude(jacocoCoverageExclusions) }
                        },
                    )
                    executionData.setFrom(
                        test.map { it.extensions.getByType<JacocoTaskExtension>().destinationFile },
                    )
                }

                test.configure { finalizedBy(reportTask) }
            }
        }
}

private val jacocoCoverageExclusions = listOf(
    "**/R.class",
    "**/R$*.class",
    "**/BuildConfig.*",
    "**/Manifest*.*",
    "android/**/*.*",
    "**/*_Factory*.*",
    "**/*_MembersInjector.class",
    "**/Hilt_*.*",
    "**/*_HiltModules*.*",
    "**/hilt_aggregated_deps/**",
    "**/dagger/hilt/**",
    "**/*Dagger*.*",
    "**/*_Impl.*",
    "**/*_Impl$*.*",
    "**/ComposableSingletons$*.*",
)
