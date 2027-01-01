package com.titan.core.data.file

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * One text document in private storage, replaced whole or not at all. A write goes to a synced scratch file beside the
 * document, then an atomic rename, under a lock.
 *
 * @param directory where the document lives.
 * @param name the document's file name.
 * @param ioDispatcher what the file work runs on.
 */
class AtomicDocument(
    private val directory: File,
    private val name: String,
    private val ioDispatcher: CoroutineDispatcher,
) {

    private val writeLock = Mutex()

    private val document: File get() = File(directory, name)

    private val scratch: File get() = File(directory, name + SCRATCH_SUFFIX)

    /** Replaces the document with what [text] produces, atomically. */
    suspend fun write(text: () -> String) {
        withContext(ioDispatcher) {
            writeLock.withLock { writeAtomically(text()) }
        }
    }

    /** What the document holds, or **null** when there is none or it cannot be read. */
    suspend fun read(): String? =
        withContext(ioDispatcher) {
            try {
                document.takeIf { it.exists() }?.readText()
            } catch (_: IOException) {
                null
            }
        }

    /** Whether there is a document, readable or not. */
    suspend fun exists(): Boolean = withContext(ioDispatcher) { document.exists() }

    /** Removes the document, and the scratch file with it. */
    suspend fun delete() {
        withContext(ioDispatcher) {
            writeLock.withLock {
                document.delete()
                scratch.delete()
            }
        }
    }

    private fun writeAtomically(text: String) {
        FileOutputStream(scratch).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
            out.fd.sync()
        }
        Files.move(
            scratch.toPath(),
            document.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    companion object {

        /** Read by `:app`'s `BackupRulesTest`. */
        const val SCRATCH_SUFFIX = ".tmp"
    }
}
