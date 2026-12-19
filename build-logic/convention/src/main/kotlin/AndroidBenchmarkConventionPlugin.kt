import com.android.build.api.dsl.TestExtension
import com.android.build.api.variant.TestAndroidComponentsExtension
import com.titan.buildlogic.AndroidSdk
import com.titan.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** `titan.android.benchmark` — the Macrobenchmark module, `:benchmark`. */
class AndroidBenchmarkConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.test")

            extensions.configure<TestExtension> {
                compileSdk {
                    version = release(AndroidSdk.COMPILE) { minorApiLevel = AndroidSdk.COMPILE_MINOR }
                }

                defaultConfig {
                    minSdk = AndroidSdk.BENCHMARK_MIN
                    targetSdk = AndroidSdk.TARGET
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }

                experimentalProperties["android.experimental.self-instrumenting"] = true

                buildTypes {
                    create("benchmark") {
                        isDebuggable = false

                        signingConfig = signingConfigs.getByName("debug")

                        matchingFallbacks += listOf("release")
                    }
                }

                lint {
                    abortOnError = true
                    lintConfig = rootProject.file("lint.xml")
                }
            }

            extensions.configure<TestAndroidComponentsExtension> {
                beforeVariants(selector().all()) { variant ->
                    variant.enable = variant.buildType == "benchmark"
                }
            }

            pluginManager.apply("titan.jvm.toolchain")

            dependencies {
                add("implementation", library("junit"))
                add("implementation", library("androidx-junit"))
                add("implementation", library("androidx-test-uiautomator"))
                add("implementation", library("androidx-benchmark-macro-junit4"))
            }
        }
}
