// proof:target core/data
package com.titan.core.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.backup.ExportFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.RandomAccessFile

/** `backup/new-backup-survives-pruning` for every set of up to six backups, each of them the new one in turn. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class PruneProof {

    private val files = AutoBackupFiles(AppBackupDirectory(ApplicationProvider.getApplicationContext<Context>()))

    @Test
    fun `the new backup is kept, then the newest before it, then those after it`() {
        val names = (1..6).map { "titan-auto-2026-0$it-01.json" }
        for (mask in 1 until (1 shl names.size)) {
            val present = names.filterIndexed { index, _ -> mask shr index and 1 == 1 }
            for (written in present) {
                for (keep in 1..names.size + 1) {
                    files.directory.deleteRecursively()
                    files.directory.mkdirs()
                    present.forEach { files.directory.resolve(it).writeText("{}") }

                    val deleted = files.prune(keep, files.directory.resolve(written))

                    val (later, others) = present.sortedDescending().partition { it > written }
                    val expected = (others + later).take(keep)
                    assertEquals(expected.toSet(), files.existing().map { it.name }.toSet())
                    assertEquals(present.size - expected.size, deleted)
                }
            }
        }
    }

    @Test
    fun `the newest backup a restore can read is kept, past the limit if need be`() {
        val names = (1..4).map { "titan-auto-2026-0$it-01.json" }
        for (readable in 0 until (1 shl names.size)) {
            val restorable = names.filterIndexed { index, _ -> readable shr index and 1 == 1 }.toSet()
            for (written in names) {
                for (keep in 1..names.size) {
                    files.directory.deleteRecursively()
                    files.directory.mkdirs()
                    names.forEach { name ->
                        RandomAccessFile(files.directory.resolve(name), "rw").use {
                            it.setLength(ExportFormat.MAX_DOCUMENT_BYTES + if (name in restorable) 0 else 1)
                        }
                    }

                    files.prune(keep, files.directory.resolve(written))

                    val (later, others) = names.sortedDescending().partition { it > written }
                    val ordered = others + later
                    val expected = ordered.take(keep) + listOfNotNull(ordered.firstOrNull { it in restorable })
                    assertEquals(expected.toSet(), files.existing().map { it.name }.toSet())
                }
            }
        }
    }
}
