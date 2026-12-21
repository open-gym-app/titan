// Google's Maven repository, and the only one asked for the groups Google publishes.
listOf(pluginManagement.repositories, dependencyResolutionManagement.repositories).forEach { repositories ->
    repositories.exclusiveContent {
        forRepository { repositories.google() }
        filter {
            includeGroupByRegex("androidx\\..*")
            includeGroupByRegex("com\\.android(\\..*)?")
            includeGroupByRegex("com\\.google\\.android\\..*")
            includeGroupByRegex("com\\.google\\.testing\\.platform")
            includeGroupByRegex("com\\.google\\.prefab")
        }
    }
}
