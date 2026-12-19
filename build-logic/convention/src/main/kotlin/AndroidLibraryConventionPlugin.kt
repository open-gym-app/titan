import com.android.build.api.dsl.LibraryExtension
import com.titan.buildlogic.AndroidSdk
import com.titan.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `titan.android.library` — the baseline every `:core:*` and `:feature:*` Android module shares: SDK levels, the JVM
 * toolchain, the project-wide lint configuration and the JVM unit-test dependencies.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                compileSdk {
                    version = release(AndroidSdk.COMPILE) { minorApiLevel = AndroidSdk.COMPILE_MINOR }
                }

                defaultConfig {
                    minSdk = AndroidSdk.MIN
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }

                lint {
                    abortOnError = true
                    lintConfig = rootProject.file("lint.xml")
                    error += "HardcodedText"
                    ignoreTestSources = true
                }
            }

            pluginManager.apply("titan.jvm.toolchain")

            dependencies {
                add("testImplementation", library("junit"))
                add("testImplementation", library("mockk"))
                add("testImplementation", library("kotlinx-coroutines-test"))
            }
        }
}
