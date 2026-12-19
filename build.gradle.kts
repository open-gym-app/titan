// The `apply false` entries put the plugins on the build script classpath for the `titan.android.*` convention plugins.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.aboutlibraries) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.sonarqube)

    // Registers `checkArchitecture`.
    id("titan.architecture")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(files("$rootDir/config/detekt/detekt.yml"))
    baseline = file("$rootDir/config/detekt/detekt-baseline.xml")
    source.setFrom(
        fileTree(rootDir) {
            include("**/src/**/*.kt")
            exclude("**/build/**")
        },
    )
}

dependencies {
    detektPlugins(libs.detekt.formatting)
}

// `sonar.host.url` and `sonar.token` come from the environment or the command line.
sonar {
    properties {
        property("sonar.projectKey", "titan")
        property("sonar.projectName", "Titan")
        property("sonar.projectDescription", "Titan - A fitness app built with Kotlin and Jetpack Compose")
        property("sonar.sourceEncoding", "UTF-8")

        property("sonar.exclusions", "**/build/**,**/generated/**")

        property("sonar.kotlin.detekt.reportPaths", "$rootDir/build/reports/detekt/detekt.xml")

        property("sonar.links.homepage", "https://github.com/open-gym-app/titan")
        property("sonar.links.ci", "https://github.com/open-gym-app/titan/actions")
        property("sonar.links.issue", "https://github.com/open-gym-app/titan/issues")
        property("sonar.links.scm", "https://github.com/open-gym-app/titan.git")
    }
}

// Runs the convention plugins' own unit tests.
val checkBuildLogic = tasks.register("checkBuildLogic") {
    group = "verification"
    description = "Runs the build-logic convention plugins' unit tests."
    dependsOn(gradle.includedBuild("build-logic").task(":convention:test"))
}

// Deprecation is an error in every module's Kotlin.
subprojects {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
        compilerOptions {
            freeCompilerArgs.add("-Xwarning-level=DEPRECATION:error")
        }
    }

    afterEvaluate {
        tasks.withType<Test>().configureEach {
            // The zone every JVM test runs in.
            systemProperty("user.timezone", "UTC")

            // The heap of one test JVM; `gradle.properties` bounds how many run at once.
            maxHeapSize = "1g"
            jvmArgs("-XX:MaxMetaspaceSize=512m")

            // One test fork per module task.
            maxParallelForks = 1

            testLogging {
                events("failed", "skipped")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                showCauses = true
                showStackTraces = true
            }
        }

        val usesRobolectric = configurations.findByName("testImplementation")?.dependencies
            ?.any { it.group == "org.robolectric" && it.name == "robolectric" } == true
        if (usesRobolectric) resolveRobolectricRuntimeThroughGradle()

        tasks.findByName("check")?.dependsOn(
            rootProject.tasks.named("detekt"),
            rootProject.tasks.named("checkArchitecture"),
            rootProject.tasks.named("checkBuildLogic"),
        )

        val isAndroidModule = plugins.hasPlugin("com.android.application") ||
            plugins.hasPlugin("com.android.library")

        // Reports JaCoCo XML and JUnit results to Sonar for every module with coverage.
        if (plugins.hasPlugin("jacoco")) {
            val jacocoXmlReportPath = if (isAndroidModule) {
                "$projectDir/build/reports/jacoco/jacocoDebugUnitTestReport/jacocoDebugUnitTestReport.xml"
            } else {
                "$projectDir/build/reports/jacoco/test/jacocoTestReport.xml"
            }
            val junitReportPath = if (isAndroidModule) {
                "$projectDir/build/test-results/testDebugUnitTest"
            } else {
                "$projectDir/build/test-results/test"
            }

            sonar {
                properties {
                    property("sonar.coverage.jacoco.xmlReportPaths", jacocoXmlReportPath)
                    property("sonar.junit.reportPaths", junitReportPath)
                }
            }
        }

        if (isAndroidModule) {
            sonar {
                properties {
                    property("sonar.androidLint.reportPaths", "$projectDir/build/reports/lint-results-debug.xml")
                }
            }
        }
    }
}

/** The Android runtimes Robolectric runs this build's tests on, one per SDK level a test asks for. */
val robolectricRuntimeModule = "org.robolectric:android-all-instrumented"
val robolectricSdkRuntimes = listOf(
    "9-robolectric-4913185-2-i7",
    "10-robolectric-5803371-i7",
    "14-robolectric-10818077-i7",
)

/** Has Gradle, not each test JVM, download the Android runtimes Robolectric runs on. */
fun Project.resolveRobolectricRuntimeThroughGradle() {
    val runtimes = robolectricSdkRuntimes.associateWith { version ->
        configurations.create("robolectricRuntime-$version") {
            isCanBeConsumed = false
            isTransitive = false
            dependencies.add(project.dependencies.create("$robolectricRuntimeModule:$version"))
        }
    }
    val jars = files(runtimes.values)

    val depsFile = layout.buildDirectory.file("robolectric/robolectric-deps.properties")
    val writeDeps = tasks.register("writeRobolectricDeps") {
        description = "Writes where Robolectric finds the Android runtimes Gradle resolved."
        inputs.files(jars).withPropertyName("runtimes")
        outputs.file(depsFile)
        doLast {
            // Keyed by `group:module:version` with the colons escaped.
            val entries = runtimes.map { (version, configuration) ->
                val key = "$robolectricRuntimeModule:$version".replace(":", "\\:")
                "$key=${configuration.singleFile.invariantSeparatorsPath}"
            }
            depsFile.get().asFile.writeText(entries.joinToString("\n", postfix = "\n"))
        }
    }

    tasks.withType<Test>().configureEach {
        dependsOn(writeDeps)
        inputs.files(jars)
            .withPropertyName("robolectricRuntimes")
            .withPathSensitivity(PathSensitivity.NONE)
        systemProperty(
            "robolectric-deps.properties",
            depsFile.get().asFile.relativeTo(workingDir).invariantSeparatorsPath,
        )
    }
}
