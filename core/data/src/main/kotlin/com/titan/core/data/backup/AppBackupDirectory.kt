package com.titan.core.data.backup

import android.content.Context
import android.os.Build
import com.titan.core.domain.backup.BackupDirectory
import com.titan.core.domain.backup.ExportFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The `backups/` directory: app-private internal storage below Android 11, the app's external files directory from
 * Android 11 on. The first [resolve] in a process moves finished backups from the other root into this one, unless
 * [everyDirectoryToWipe] came first; both take the same lock. Call it off the main thread.
 */
@Singleton
class AppBackupDirectory @Inject constructor(@param:ApplicationContext private val context: Context) :
    BackupDirectory {

    private val lock = Any()

    @Volatile
    private var settled = false

    override fun resolve(): File {
        val directory = File(root(), BackupDirectory.NAME)
        if (!settled) settle(directory)
        return directory
    }

    override fun everyDirectory(): List<File> {
        val current = File(root(), BackupDirectory.NAME)
        return (listOf(current) + roots().map { File(it, BackupDirectory.NAME) }).distinct()
    }

    /** Every root a wipe has to empty. Also cancels this process's move. */
    override fun everyDirectoryToWipe(): List<File> {
        synchronized(lock) { settled = true }
        return everyDirectory()
    }

    private fun roots(): List<File> = listOfNotNull(context.getExternalFilesDir(null), context.filesDir)

    /** `filesDir` below Android 11; from it, the external files directory when there is one. */
    private fun root(): File =
        if (Build.VERSION.SDK_INT >= FIRST_SCOPED_SDK) {
            context.getExternalFilesDir(null) ?: context.filesDir
        } else {
            context.filesDir
        }

    /** Moves into [directory] whatever is in the other root's `backups/`, once per process. */
    private fun settle(directory: File) {
        synchronized(lock) {
            if (settled) return
            roots()
                .map { File(it, BackupDirectory.NAME) }
                .filter { it != directory }
                .forEach { moveBackups(from = it, into = directory) }
            settled = true
        }
    }

    private fun moveBackups(
        from: File,
        into: File,
    ) {
        val files = from.listFiles().orEmpty().filter { it.isFile && it.name.startsWith(PREFIX) }
        for (file in files) {
            when {
                file.name.endsWith(SUFFIX) -> move(file, File(into, file.name))
                file.name.endsWith(SUFFIX + SCRATCH_SUFFIX) -> file.delete()
            }
        }
        from.delete()
    }

    private fun move(
        source: File,
        target: File,
    ) {
        if (target.exists()) {
            source.delete()
            return
        }
        if (source.length() > ExportFormat.MAX_DOCUMENT_BYTES) return
        target.parentFile?.mkdirs()
        if (source.renameTo(target)) return
        val scratch = File(target.path + SCRATCH_SUFFIX)
        runCatching {
            FileOutputStream(scratch).use { out ->
                source.inputStream().use { it.copyTo(out) }
                out.fd.sync()
            }
            if (!scratch.renameTo(target)) throw IOException("could not move ${scratch.name} into place")
            source.delete()
        }.onFailure { scratch.delete() }
    }

    private companion object {

        /** The first SDK level that keeps the backups in the external files directory. */
        const val FIRST_SCOPED_SDK = Build.VERSION_CODES.R

        /** What every backup file the app writes starts with. */
        const val PREFIX = "titan-"
        const val SUFFIX = ".json"

        /** The scratch suffix both writers append while a file is being written. */
        const val SCRATCH_SUFFIX = ".tmp"
    }
}
