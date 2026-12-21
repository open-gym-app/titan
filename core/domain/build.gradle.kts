plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    jacoco
    `java-test-fixtures`
    id("titan.jvm.toolchain")
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

// The line coverage floor of the whole module.
private val lineFloor = "0.95".toBigDecimal()

// The line coverage floor of every package.
private val packageLineFloor = "0.95".toBigDecimal()

// The branch coverage floor of every package but [generatedHeavyPackages].
private val packageBranchFloor = "0.75".toBigDecimal()

// The packages of data holders, held to the module-wide line floor only.
private val generatedHeavyPackages = listOf(
    "com.titan.core.domain.model",
    "com.titan.core.domain.backup.model",
)

// The seeded catalogue, an input of the import parsers' tests.
private val seedCatalogue = file("../data/src/main/assets/seed/exercises.sql")

// The plain CSV import format's example files, an input of the parser's tests.
private val importCsvExamples = files("../../docs/import-csv-workouts.csv", "../../docs/import-csv-measurements.csv")

tasks.test {
    finalizedBy(tasks.jacocoTestReport)

    inputs.file(seedCatalogue).withPathSensitivity(PathSensitivity.NONE)
    inputs.files(importCsvExamples).withPathSensitivity(PathSensitivity.NAME_ONLY)
}

// Leaves the generated `DefaultImpls` classes out of coverage.
tasks.withType<JacocoReportBase>().configureEach {
    classDirectories.setFrom(
        sourceSets.main.get().output.classesDirs.asFileTree.matching { exclude("**/*\$DefaultImpls.class") },
    )
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
        csv.required = false
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.jacocoTestReport)
    violationRules {
        // The module-wide floor.
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = lineFloor
            }
        }

        // The per-package floors.
        rule {
            element = "PACKAGE"
            excludes = generatedHeavyPackages
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = packageLineFloor
            }
            limit {
                counter = "BRANCH"
                value = "COVEREDRATIO"
                minimum = packageBranchFloor
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testFixturesImplementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
}
