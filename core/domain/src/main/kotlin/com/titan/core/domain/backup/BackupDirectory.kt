package com.titan.core.domain.backup

import java.io.File

/** Where this device keeps its backup files: every manual export and every automatic backup. */
fun interface BackupDirectory {

    /** The directory, ready to list or write into once created. */
    fun resolve(): File

    /** Every `backups/` a backup can have been written to, [resolve]'s first. */
    fun everyDirectory(): List<File> = listOf(resolve())

    /** Every `backups/` directory that "Delete all data" empties. */
    fun everyDirectoryToWipe(): List<File> = everyDirectory()

    companion object {

        /** `backups/`, the directory's own name under whichever root [resolve] picks. */
        const val NAME = "backups"
    }
}
