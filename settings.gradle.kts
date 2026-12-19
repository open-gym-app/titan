pluginManagement {
    // The `titan.android.*` convention plugins.
    includeBuild("build-logic")

    // Google's repository, filtered to Google's own groups.
    apply(from = "gradle/google.settings.gradle.kts")

    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "titan"

include(":app")
include(":core:domain")
include(":core:data")
include(":core:ui")

// Shared test support.
include(":core:testing")

// One module per vertical slice, reachable only from `:app`.
include(":feature:onboarding")
include(":feature:home")
include(":feature:session")
include(":feature:history")
include(":feature:progression")
include(":feature:settings")
include(":feature:titan")

// The on-device benchmarks.
include(":benchmark")
