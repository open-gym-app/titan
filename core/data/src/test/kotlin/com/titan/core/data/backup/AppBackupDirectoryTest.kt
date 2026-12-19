package com.titan.core.data.backup

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.backup.ExportFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

/**
 * Which root the backups live under on which Android version, and the move that follows an install from one to the
 * other.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class AppBackupDirectoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val internal: File get() = File(context.filesDir, "backups")
    private val external: File get() = File(requireNotNull(context.getExternalFilesDir(null)), "backups")

    @Before
    fun emptyBothRoots() {
        internal.deleteRecursively()
        external.deleteRecursively()
    }

    @Test
    @Config(sdk = [28])
    fun `below Android 11 backups are in internal storage`() {
        assertEquals(internal, AppBackupDirectory(context).resolve())
    }

    @Test
    @Config(sdk = [29])
    fun `on Android 10 backups are in internal storage too`() {
        assertEquals(internal, AppBackupDirectory(context).resolve())
    }

    @Test
    fun `from Android 11 backups are in the external files directory`() {
        assertEquals(external, AppBackupDirectory(context).resolve())
    }

    @Test
    fun `from Android 11 a device with no external volume keeps them in internal storage`() {
        val noExternalVolume = object : ContextWrapper(context) {
            override fun getExternalFilesDir(type: String?): File? = null
        }

        assertEquals(internal, AppBackupDirectory(noExternalVolume).resolve())
    }

    @Test
    @Config(sdk = [28])
    fun `below Android 11 an older install's backups are moved out of shared storage`() {
        write(external, "titan-auto-2026-11-01.json", "auto")
        write(external, "titan-backup-2026-11-09-1432.json", "manual")
        write(external, "titan-auto-2026-11-08.json.tmp", "partial")
        write(external, "notes.txt", "not ours")

        val directory = AppBackupDirectory(context).resolve()

        assertEquals(listOf("titan-auto-2026-11-01.json", "titan-backup-2026-11-09-1432.json"), names(directory))
        assertEquals("auto", File(directory, "titan-auto-2026-11-01.json").readText())
        assertEquals("manual", File(directory, "titan-backup-2026-11-09-1432.json").readText())
        assertEquals(listOf("notes.txt"), names(external))
    }

    @Test
    @Config(sdk = [28])
    fun `the emptied shared-storage directory is removed`() {
        write(external, "titan-auto-2026-11-01.json", "auto")

        AppBackupDirectory(context).resolve()

        assertFalse(external.exists())
    }

    @Test
    @Config(sdk = [28])
    fun `the move runs once per process and again harmlessly in the next`() {
        write(external, "titan-auto-2026-11-01.json", "first")
        val process = AppBackupDirectory(context)
        process.resolve()

        write(external, "titan-auto-2026-11-08.json", "second")
        assertEquals(listOf("titan-auto-2026-11-01.json"), names(process.resolve()))

        val nextProcess = AppBackupDirectory(context)
        assertEquals(
            listOf("titan-auto-2026-11-01.json", "titan-auto-2026-11-08.json"),
            names(nextProcess.resolve()),
        )
        assertEquals("first", File(internal, "titan-auto-2026-11-01.json").readText())
        assertFalse(external.exists())
    }

    @Test
    @Config(sdk = [28])
    fun `a backup already in place is kept over the copy in shared storage`() {
        write(internal, "titan-auto-2026-11-01.json", "in place")
        write(external, "titan-auto-2026-11-01.json", "left behind")

        AppBackupDirectory(context).resolve()

        assertEquals("in place", File(internal, "titan-auto-2026-11-01.json").readText())
        assertFalse(external.exists())
    }

    @Test
    fun `from Android 11 backups left in internal storage follow the directory`() {
        write(internal, "titan-backup-2026-11-09-1432.json", "manual")

        val directory = AppBackupDirectory(context).resolve()

        assertEquals(external, directory)
        assertEquals("manual", File(directory, "titan-backup-2026-11-09-1432.json").readText())
        assertFalse(internal.exists())
    }

    @Test
    @Config(sdk = [28])
    fun `a backup too large to restore is left where it is`() {
        write(external, "titan-auto-2026-11-01.json", "auto")
        external.mkdirs()
        RandomAccessFile(File(external, "titan-backup-2026-11-09-1432.json"), "rw").use {
            it.setLength(ExportFormat.MAX_DOCUMENT_BYTES + 1)
        }

        val directory = AppBackupDirectory(context).resolve()

        assertEquals(listOf("titan-auto-2026-11-01.json"), names(directory))
        assertEquals(listOf("titan-backup-2026-11-09-1432.json"), names(external))
    }

    @Test
    @Config(sdk = [28])
    fun `asking for every directory to wipe first settles the process without moving anything`() {
        write(external, "titan-auto-2026-11-01.json", "auto")
        val process = AppBackupDirectory(context)

        val directories = process.everyDirectoryToWipe()

        assertEquals(listOf(internal, external), directories)
        assertEquals(listOf("titan-auto-2026-11-01.json"), names(external))
        assertEquals(internal, process.resolve())
        assertFalse(internal.exists())
        assertTrue(File(external, "titan-auto-2026-11-01.json").isFile)
    }

    @Test
    @Config(sdk = [28])
    fun `asking for every directory to look in still lets the move run`() {
        write(external, "titan-auto-2026-11-01.json", "auto")
        val process = AppBackupDirectory(context)

        assertEquals(listOf(internal, external), process.everyDirectory())
        assertTrue(File(external, "titan-auto-2026-11-01.json").isFile)

        assertEquals(listOf("titan-auto-2026-11-01.json"), names(process.resolve()))
        assertFalse(external.exists())
    }

    @Test
    fun `nothing to move is not a failure, and creates nothing`() {
        AppBackupDirectory(context).resolve()

        assertFalse(internal.exists())
        assertFalse(external.exists())
    }

    private fun write(
        directory: File,
        name: String,
        contents: String,
    ) {
        directory.mkdirs()
        File(directory, name).writeText(contents)
    }

    private fun names(directory: File): List<String> = directory.list().orEmpty().sorted()
}
