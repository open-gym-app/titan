package com.titan.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/** Fails the build on a module dependency [ArchitectureRules] does not allow. */
internal abstract class CheckModuleDependencies : DefaultTask() {

    @get:Input
    abstract val moduleGraph: MapProperty<String, Set<String>>

    /** The graph the last successful run accepted. */
    @get:OutputFile
    abstract val acceptedGraph: RegularFileProperty

    @TaskAction
    fun check() {
        val graph = moduleGraph.get()
        val violations = ArchitectureRules.violationsIn(graph)
        if (violations.isNotEmpty()) {
            throw GradleException(
                buildString {
                    appendLine("The module dependency graph violates docs/ARCHITECTURE.md:")
                    violations.forEach { appendLine("  $it") }
                    appendLine()
                    append(
                        "Extract the shared concern into :core:domain (if it is a contract) or " +
                            ":core:ui (if it is a visual primitive), rather than relaxing the rule.",
                    )
                },
            )
        }

        logger.lifecycle("Module graph matches docs/ARCHITECTURE.md (${graph.size} modules).")
        acceptedGraph.get().asFile.apply {
            parentFile.mkdirs()
            writeText(
                graph.toSortedMap()
                    .entries
                    .joinToString("\n") { (module, dependencies) ->
                        "$module -> ${dependencies.sorted().joinToString(", ").ifEmpty { "(none)" }}"
                    }
                    .plus("\n"),
            )
        }
    }
}
