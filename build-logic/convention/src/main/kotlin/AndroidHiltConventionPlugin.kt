import com.titan.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** `titan.android.hilt` — Hilt and the KSP processor that generates its components. */
class AndroidHiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("titan.android.library")
            pluginManager.apply("com.google.devtools.ksp")
            pluginManager.apply("com.google.dagger.hilt.android")

            dependencies {
                add("implementation", library("hilt-android"))
                add("ksp", library("hilt-compiler"))
                constraints { add("ksp", library("kotlin-metadata-jvm")) }
            }
        }
}
