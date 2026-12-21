import com.titan.buildlogic.CheckModuleDependencies
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.kotlin.dsl.register

/**
 * `titan.architecture` — registers `checkArchitecture`, which asserts the module dependency graph against
 * docs/ARCHITECTURE.md.
 */
class ArchitectureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            require(this == rootProject) {
                "titan.architecture applies to the root project; it was applied to $path"
            }

            tasks.register<CheckModuleDependencies>("checkArchitecture") {
                group = "verification"
                description = "Asserts the module dependency graph against docs/ARCHITECTURE.md."

                moduleGraph.set(
                    provider {
                        subprojects
                            .filter { it.buildFile.exists() }
                            .associate { it.path to it.projectDependencyPaths() }
                    },
                )

                acceptedGraph.set(
                    target.layout.buildDirectory.file("reports/architecture/module-graph.txt"),
                )
            }
            Unit
        }
}

/** Every `project(":x")` this module declares, across every configuration. */
private fun Project.projectDependencyPaths(): Set<String> =
    configurations.flatMapTo(mutableSetOf()) { configuration ->
        configuration.dependencies.withType(ProjectDependency::class.java)
            .map { it.path }
            .filterNot { it == path }
    }
