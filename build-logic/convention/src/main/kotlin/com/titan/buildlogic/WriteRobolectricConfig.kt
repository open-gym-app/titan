package com.titan.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

/** Writes the `robolectric.properties` that pins JVM unit tests to [AndroidSdk.ROBOLECTRIC] and to [QUALIFIERS]. */
internal abstract class WriteRobolectricConfig : DefaultTask() {

    @get:Input
    abstract val sdk: Property<Int>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun write() {
        outputDirectory.get().asFile.resolve("robolectric.properties")
            .writeText("sdk=${sdk.get()}\nqualifiers=$QUALIFIERS\n")
    }

    private companion object {

        /** The locale every JVM test runs in. */
        const val QUALIFIERS = "en-rUS"
    }
}
