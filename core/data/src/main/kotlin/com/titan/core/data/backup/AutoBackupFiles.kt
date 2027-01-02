package com.titan.core.data.backup

import com.titan.core.domain.backup.BackupDirectory
import com.titan.core.domain.backup.ExportFormat
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Names, finds and prunes the automatic backups: `titan-auto-<yyyy-MM-dd>.json`, one per day. Retention only looks at
 * names of that form and never deletes any other file.
 */
@Singleton
class AutoBackupFiles @Inject constructor(private val backupDirectory: BackupDirectory) {

    /** `backups/`, not created here. The first read in a process may move files: call it off the main thread. */
    val directory: File get() = backupDirectory.resolve()

    /** Every `backups/` a backup can have been written to, for "delete all data", which has to find every copy. */
    val everyDirectoryToWipe: List<File> get() = backupDirectory.everyDirectoryToWipe()

    /** The file a run started at [at] writes, named for that day in the device's own zone. */
    fun fileFor(at: Long): File {
        val stamp = FILE_NAME_FORMAT.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
        return File(directory, "$PREFIX$stamp$SUFFIX")
    }

    /** The scratch sibling [destination] is written to before it is renamed into place. Creates the directory. */
    fun scratchFor(destination: File): File {
        directory.mkdirs()
        return File(destination.path + SCRATCH_SUFFIX)
    }

    /** The finished automatic backups, newest first by name. */
    fun existing(): List<File> =
        directory.listFiles().orEmpty()
            .filter { it.isFile && FILE_NAME.matches(it.name) }
            .sortedByDescending { it.name }

    /**
     * Deletes every automatic backup but [keep] and, when a restore can read none of those, the next one it can read.
     * Also deletes every `titan-auto-<yyyy-MM-dd>.json.tmp` a killed run left. Best-effort. Call it after the run's own
     * write.
     *
     * Proof: `backup/new-backup-survives-pruning`.
     *
     * @param keep how many to leave behind: [written], then the newest of those dated before it, then the newest of those
     *   dated after it, which a wrong clock named.
     * @param written the file the run wrote, or null to go by the dates alone.
     */
    fun prune(
        keep: Int,
        written: File? = null,
    ): Int {
        val (later, others) = existing().partition { written != null && it.name > written.name }
        val kept = (others + later).take(keep.coerceAtLeast(0))
        val older = (others + later).drop(kept.size)
        val restorable = if (kept.none(::isRestorable)) older.firstOrNull(::isRestorable) else null
        return (older - setOfNotNull(restorable) + scratchFiles()).count { it.delete() }
    }

    private fun isRestorable(backup: File): Boolean = ExportFormat.isRestorable(backup.length())

    private fun scratchFiles(): List<File> =
        directory.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(SCRATCH_SUFFIX) }
            .filter { FILE_NAME.matches(it.name.removeSuffix(SCRATCH_SUFFIX)) }

    private companion object {

        private const val PREFIX = "titan-auto-"
        private const val SUFFIX = ".json"

        private const val SCRATCH_SUFFIX = ".tmp"

        private val FILE_NAME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

        /** What [fileFor] names a file. */
        private val FILE_NAME = Regex("""titan-auto-\d{4}-\d{2}-\d{2}\.json""")
    }
}
