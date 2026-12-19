import com.titan.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/** `titan.android.feature` — everything a `:feature:*` vertical slice needs. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("titan.android.library")
            pluginManager.apply("titan.android.compose")
            pluginManager.apply("titan.android.hilt")

            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

            dependencies {
                add("implementation", project(":core:domain"))
                add("implementation", project(":core:ui"))
                add("testImplementation", testFixtures(project(":core:domain")))

                add("implementation", library("androidx-navigation-compose"))

                add("implementation", library("androidx-lifecycle-viewmodel-compose"))
                add("implementation", library("androidx-hilt-navigation-compose"))
            }
        }
}
