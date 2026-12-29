package com.titan.buildlogic

/** The dependency directions from docs/ARCHITECTURE.md, in a form a build can enforce. */
internal object ArchitectureRules {

    /** A module with no rule is a violation, not an exemption. */
    private val allowed: List<Pair<(String) -> Boolean, Set<String>?>> = listOf(
        { path: String -> path == ":app" } to null,

        { path: String -> path == ":core:domain" } to emptySet(),

        { path: String -> path == ":core:data" } to setOf(":core:domain"),

        { path: String -> path == ":core:ui" } to setOf(":core:domain", ":core:testing"),

        { path: String -> path == ":core:testing" } to emptySet(),

        { path: String -> path.startsWith(":feature:") } to setOf(":core:domain", ":core:ui", ":core:testing"),

        { path: String -> path == ":benchmark" } to setOf(":app"),
    )

    /** A dependency the architecture does not allow, and why. */
    data class Violation(
        val from: String,
        val to: String,
        val reason: String,
    ) {
        override fun toString(): String = "$from -> $to: $reason"
    }

    /**
     * @param graph every module's declared project dependencies, keyed by Gradle path.
     * @return the violations, in a stable order.
     */
    fun violationsIn(graph: Map<String, Set<String>>): List<Violation> =
        graph.toSortedMap().flatMap { (module, dependencies) ->
            val permitted = permittedFor(module)
            when (permitted) {
                null -> emptyList()

                else -> dependencies.sorted()
                    .filterNot { it in permitted }
                    .map { Violation(module, it, reasonFor(module, it, permitted)) }
            }
        } + unknownModules(graph)

    private fun permittedFor(module: String): Set<String>? =
        allowed.firstOrNull { (matches, _) -> matches(module) }?.second

    private fun isKnown(module: String): Boolean = allowed.any { (matches, _) -> matches(module) }

    private fun unknownModules(graph: Map<String, Set<String>>): List<Violation> =
        graph.keys.sorted().filterNot(::isKnown).map { module ->
            Violation(
                from = module,
                to = "(none)",
                reason = "no rule for this module. Add it to docs/ARCHITECTURE.md and to " +
                    "ArchitectureRules, so what it may depend on is a decision rather than an accident",
            )
        }

    private fun reasonFor(
        from: String,
        to: String,
        permitted: Set<String>,
    ): String =
        when {
            from.startsWith(":feature:") && to.startsWith(":feature:") ->
                "features are independent vertical slices; cross-feature navigation goes through :app"

            to == ":core:data" ->
                "only :app and :core:data itself may touch the data layer — go through :core:domain"

            permitted.isEmpty() ->
                "$from must depend on nothing at all"

            else ->
                "$from may only depend on ${permitted.sorted().joinToString(", ")}"
        }
}
