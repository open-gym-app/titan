package com.titan.core.data.backup

import android.content.Context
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

/** Naming and retention: the two rules that decide what a user is left holding three weeks in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class AutoBackupFilesTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val files = AutoBackupFiles(AppBackupDirectory(context))

    @Before
    fun emptyTheDirectory() {
        files.directory.deleteRecursively()
    }

    @Test
    fun `a run is named for the day it was taken`() {
        assertEquals("titan-auto-2026-04-26.json", files.fileFor(SUNDAY).name)
    }

    @Test
    fun `two runs on the same day name the same file`() {
        assertEquals(files.fileFor(SUNDAY).name, files.fileFor(SUNDAY + HOUR_MILLIS).name)
    }

    @Test
    fun `the scratch file is a sibling that is not itself a backup`() {
        val destination = files.fileFor(SUNDAY)
        val scratch = files.scratchFor(destination)

        assertEquals(destination.parentFile, scratch.parentFile)
        assertEquals("${destination.name}.tmp", scratch.name)
    }

    @Test
    fun `asking for the scratch file creates the directory`() {
        assertFalse(files.directory.exists())

        files.scratchFor(files.fileFor(SUNDAY))

        assertTrue(files.directory.isDirectory)
    }

    @Test
    fun `the newest backups are listed first`() {
        write("titan-auto-2026-04-12.json")
        write("titan-auto-2026-04-26.json")
        write("titan-auto-2026-04-19.json")

        assertEquals(
            listOf("titan-auto-2026-04-26.json", "titan-auto-2026-04-19.json", "titan-auto-2026-04-12.json"),
            files.existing().map { it.name },
        )
    }

    @Test
    fun `only finished automatic backups are listed`() {
        write("titan-auto-2026-04-26.json")
        write("titan-backup-2026-04-26-1432.json")
        write("titan-auto-2026-04-27.json.tmp")
        write("notes.txt")

        assertEquals(listOf("titan-auto-2026-04-26.json"), files.existing().map { it.name })
    }

    @Test
    fun `pruning keeps the newest and deletes the rest`() {
        listOf(
            "titan-auto-2026-04-05.json",
            "titan-auto-2026-04-12.json",
            "titan-auto-2026-04-19.json",
            "titan-auto-2026-04-26.json",
        ).forEach(::write)

        assertEquals(1, files.prune(keep = 3))
        assertEquals(
            listOf("titan-auto-2026-04-26.json", "titan-auto-2026-04-19.json", "titan-auto-2026-04-12.json"),
            files.existing().map { it.name },
        )
    }

    @Test
    fun `a backup dated after the new one makes room for those before it`() {
        val names = listOf(
            "titan-auto-2026-04-12.json",
            "titan-auto-2026-04-19.json",
            "titan-auto-2026-04-26.json",
            "titan-auto-2031-01-01.json",
            "titan-auto-2031-01-08.json",
        )
        names.forEach(::write)

        assertEquals(1, files.prune(keep = 4, written = files.fileFor(SUNDAY)))
        assertEquals(names - "titan-auto-2031-01-01.json", files.existing().map { it.name }.sorted())

        assertEquals(1, files.prune(keep = 3, written = files.fileFor(SUNDAY)))
        assertEquals(names.take(3), files.existing().map { it.name }.sorted())
    }

    @Test
    fun `pruning leaves a manual export alone`() {
        write("titan-backup-2026-01-01-0900.json")
        write("titan-auto-2026-04-19.json")
        write("titan-auto-2026-04-26.json")

        files.prune(keep = 1)

        assertTrue(File(files.directory, "titan-backup-2026-01-01-0900.json").exists())
        assertEquals(listOf("titan-auto-2026-04-26.json"), files.existing().map { it.name })
    }

    @Test
    fun `the newest backup a restore can read outlives those too large for one`() {
        write("titan-auto-2026-03-29.json")
        write("titan-auto-2026-04-05.json")
        val tooLarge = listOf(
            "titan-auto-2026-04-12.json",
            "titan-auto-2026-04-19.json",
            "titan-auto-2026-04-26.json",
        ).onEach(::writeTooLarge)

        assertEquals(1, files.prune(keep = 3, written = files.fileFor(SUNDAY)))
        assertEquals(listOf("titan-auto-2026-04-05.json") + tooLarge, files.existing().map { it.name }.sorted())

        write("titan-auto-2026-04-26.json")

        assertEquals(1, files.prune(keep = 3, written = files.fileFor(SUNDAY)))
        assertEquals(tooLarge, files.existing().map { it.name }.sorted())
    }

    @Test
    fun `pruning deletes the scratch files a killed run left, and no one else's`() {
        write("titan-auto-2026-04-19.json.tmp")
        write("titan-auto-2026-04-26.json")
        write("titan-backup-2026-04-26-1432.json.tmp")
        write("notes.tmp")

        assertEquals(1, files.prune(keep = 3))

        assertEquals(
            listOf("notes.tmp", "titan-auto-2026-04-26.json", "titan-backup-2026-04-26-1432.json.tmp"),
            files.directory.list().orEmpty().sorted(),
        )
    }

    @Test
    fun `a file whose name is not a day is neither counted nor deleted`() {
        val foreign = listOf(
            "titan-auto-2026-04-05 (1).json",
            "titan-auto-2026-04-05 (1).json.tmp",
            "titan-auto-before-reset.json",
        )
        val dated = listOf(
            "titan-auto-2026-04-12.json",
            "titan-auto-2026-04-19.json",
            "titan-auto-2026-04-26.json",
        )
        (foreign + dated).forEach(::write)

        assertEquals(0, files.prune(keep = 3))

        assertEquals((foreign + dated).sorted(), files.directory.list().orEmpty().sorted())
    }

    @Test
    fun `pruning under the limit deletes nothing`() {
        write("titan-auto-2026-04-26.json")

        assertEquals(0, files.prune(keep = 3))
        assertEquals(1, files.existing().size)

        files.directory.deleteRecursively()
        assertEquals(0, files.prune(keep = 3))
    }

    /** A sparse file one byte past what a restore reads. */
    private fun writeTooLarge(name: String) {
        write(name)
        RandomAccessFile(File(files.directory, name), "rw").use { it.setLength(ExportFormat.MAX_DOCUMENT_BYTES + 1) }
    }

    private fun write(name: String) {
        files.directory.mkdirs()
        File(files.directory, name).writeText("{}")
    }

    private companion object {

        /** 2026-04-26 00:00 UTC. */
        const val SUNDAY = 1_777_161_600_000L

        const val HOUR_MILLIS = 3_600_000L
    }
}
