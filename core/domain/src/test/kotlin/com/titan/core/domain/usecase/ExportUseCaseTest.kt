package com.titan.core.domain.usecase

import app.cash.turbine.test
import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.backup.asSource
import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ExportProgress
import com.titan.core.domain.backup.sampleDocument
import com.titan.core.domain.backup.samplePreferences
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.fake.FakeBackupRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.repository.BackupRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * What an export produces, how it reports itself, and — the part that matters on a phone — that it never holds the
 * history it is writing.
 */
class ExportUseCaseTest {

    private val stored = sampleDocument()
    private val backup = FakeBackupRepository(stored)
    private val preferences = FakeUserPreferencesRepository()
    private val clock = MutableClock(now = EXPORTED_AT)

    /** This class's own lock. */
    private val lock = BackupLock()

    @Test
    fun `the document written is the database, stamped with the clock and the build`() =
        runTest {
            val text = StringBuilder()

            exporter().invoke(ExportSink { text.append(it) }, APP_VERSION).toList()

            val document = (ExportFormat.decode(text.toString().asSource()) as ExportFormat.Decoded.Success).document
            assertEquals(EXPORTED_AT, document.exportedAt)
            assertEquals(APP_VERSION, document.appVersion)
            assertEquals(ExportDocument.SCHEMA_VERSION, document.schemaVersion)
        }

    @Test
    fun `every table's rows come back in the order they were stored`() =
        runTest {
            val text = StringBuilder()

            exporter().invoke(ExportSink { text.append(it) }, APP_VERSION).toList()

            val document = (ExportFormat.decode(text.toString().asSource()) as ExportFormat.Decoded.Success).document
            BackupTable.entries.forEach { table ->
                assertEquals("${table.tableName} did not round-trip", stored.rows(table), document.rows(table))
            }
        }

    @Test
    fun `the settings in the file are the settings the store holds`() =
        runTest {
            preferences.setUnitSystem(UnitSystem.IMPERIAL)
            preferences.setTheme(ThemePreference.DARK)
            val text = StringBuilder()

            exporter().invoke(ExportSink { text.append(it) }, APP_VERSION).toList()

            val document = (ExportFormat.decode(text.toString().asSource()) as ExportFormat.Decoded.Success).document
            assertEquals(preferences.observe().first().toPayload(), document.preferences)
            assertEquals("IMPERIAL", document.preferences.unitSystem)
            assertEquals("DARK", document.preferences.theme)
        }

    @Test
    fun `progress ends with exactly one completion carrying every row written`() =
        runTest {
            val emissions = exporter().invoke(ExportSink { }, APP_VERSION).toList()

            val completions = emissions.filterIsInstance<ExportProgress.Complete>()
            assertEquals(1, completions.size)
            assertEquals(emissions.last(), completions.single())
            assertEquals(stored.rowCount, completions.single().rowsWritten)
        }

    @Test
    fun `progress is determinate from the first emission`() =
        runTest {
            exporter().invoke(ExportSink { }, APP_VERSION).test {
                val first = awaitItem()
                assertEquals(stored.rowCount, first.rowsTotal)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `progress never goes backwards and never overshoots the total`() =
        runTest {
            val emissions = exporter().invoke(ExportSink { }, APP_VERSION).toList()

            emissions.zipWithNext { earlier, later ->
                assertTrue("progress went backwards", later.rowsWritten >= earlier.rowsWritten)
            }
            assertTrue(emissions.all { it.rowsWritten <= stored.rowCount })
        }

    @Test
    fun `every table is named by at least one emission, empty ones included`() =
        runTest {
            val emissions = exporter(FakeBackupRepository(emptyDocument())).invoke(ExportSink { }, APP_VERSION).toList()

            val named = emissions.filterIsInstance<ExportProgress.Writing>().map { it.table }.toSet()
            assertEquals(BackupTable.entries.toSet(), named)
        }

    @Test
    fun `a database with nothing in it exports a document with nothing in it`() =
        runTest {
            val text = StringBuilder()
            val empty = FakeBackupRepository(emptyDocument())

            val emissions = exporter(empty).invoke(ExportSink { text.append(it) }, APP_VERSION).toList()

            assertEquals(0L, (emissions.last() as ExportProgress.Complete).rowsWritten)
            val document = (ExportFormat.decode(text.toString().asSource()) as ExportFormat.Decoded.Success).document
            assertEquals(0L, document.rowCount)
        }

    @Test
    fun `no read asks for more rows than the page size`() =
        runTest {
            exporter(pageSize = 1).invoke(ExportSink { }, APP_VERSION).toList()

            assertTrue(backup.pageRequests.isNotEmpty())
            assertTrue(backup.pageRequests.all { it.limit == 1 })
        }

    @Test
    fun `a table longer than one page is read from successive offsets`() =
        runTest {
            exporter(pageSize = 1).invoke(ExportSink { }, APP_VERSION).toList()

            val offsets = backup.pageRequests.filter { it.table == BackupTable.EXERCISE }.map { it.offset }
            assertEquals(listOf(0, 1, 2), offsets)
        }

    @Test
    fun `a table shorter than a page is read once`() =
        runTest {
            exporter(pageSize = 500).invoke(ExportSink { }, APP_VERSION).toList()

            assertEquals(1, backup.pageRequests.count { it.table == BackupTable.EXERCISE })
        }

    @Test
    fun `the page size does not change the file`() =
        runTest {
            val small = StringBuilder()
            val large = StringBuilder()

            exporter(pageSize = 1).invoke(ExportSink { small.append(it) }, APP_VERSION).toList()
            exporter(pageSize = 5_000).invoke(ExportSink { large.append(it) }, APP_VERSION).toList()

            assertEquals(small.toString(), large.toString())
        }

    @Test
    fun `every read happens inside one read transaction`() =
        runTest {
            exporter(pageSize = 1).invoke(ExportSink { }, APP_VERSION).toList()

            assertTrue("the export should have paged", backup.pageRequests.size > BackupTable.entries.size)
            assertEquals(0, backup.readsOutsideTransaction)
        }

    @Test
    fun `progress names every page in order, with the rows written up to it`() =
        runTest {
            val emissions = exporter(pageSize = 1).invoke(ExportSink { }, APP_VERSION).toList()

            var rows = 0L
            val expected = BackupTable.entries.flatMap { table ->
                val size = stored.rows(table).size
                val pages = List(size) { ExportProgress.Writing(table, ++rows, stored.rowCount) }
                pages + ExportProgress.Writing(table, rows, stored.rowCount)
            }
            assertEquals(expected + ExportProgress.Complete(stored.rowCount, stored.rowCount), emissions)
        }

    @Test
    fun `a slow sink is given one chunk at a time and holds the reads one page ahead`() =
        runTest {
            val pagesReadAtWrite = mutableListOf<Int>()
            var writing = 0
            var mostAtOnce = 0
            val sink = ExportSink {
                mostAtOnce = maxOf(mostAtOnce, ++writing)
                delay(SLOW_WRITE_MS)
                pagesReadAtWrite += backup.pageRequests.size
                writing--
            }

            exporter(pageSize = 1, encoder = StandardTestDispatcher(testScheduler)).invoke(sink, APP_VERSION).toList()

            assertEquals(1, mostAtOnce)
            // The header, then the first table's opening and its first row: page one written, page two waiting.
            assertEquals(listOf(0, 2, 2), pagesReadAtWrite.take(3))
            assertTrue(
                "reads ran more than one page ahead: $pagesReadAtWrite",
                pagesReadAtWrite.zipWithNext().all { (earlier, later) -> later - earlier <= 2 },
            )
        }

    @Test
    fun `a sink that fails ends the export with its error and stops the reads`() =
        runTest {
            val text = StringBuilder()
            val emissions = mutableListOf<ExportProgress>()
            var chunks = 0
            val sink = ExportSink {
                if (++chunks == FAILING_CHUNK) throw IOException(DISK_FULL)
                text.append(it)
            }

            val failure = runCatching {
                exporter(pageSize = 1).invoke(sink, APP_VERSION).collect { emissions += it }
            }.exceptionOrNull()

            assertTrue("expected the sink's error, got $failure", failure is IOException)
            assertEquals(DISK_FULL, failure?.message)
            assertEquals("nothing may be written after the failure", FAILING_CHUNK, chunks)
            assertTrue(emissions.none { it is ExportProgress.Complete })
            assertTrue(backup.pageRequests.size < BackupTable.entries.size)
            assertFalse(backup.inReadTransaction)
        }

    @Test
    fun `a sink that fails on the last page ends the export with its error`() =
        runTest {
            var chunks = 0
            exporter().invoke(ExportSink { chunks++ }, APP_VERSION).toList()
            val lastPage = chunks - 1
            chunks = 0
            val emissions = mutableListOf<ExportProgress>()
            val sink = ExportSink { if (++chunks == lastPage) throw IOException(DISK_FULL) }

            val failure = runCatching {
                exporter().invoke(sink, APP_VERSION).collect { emissions += it }
            }.exceptionOrNull()

            assertEquals(DISK_FULL, failure?.message)
            assertEquals("the document may not be closed after the failure", lastPage, chunks)
            assertTrue(emissions.none { it is ExportProgress.Complete })
        }

    @Test
    fun `a sink that times out on any page ends the export with its error`() =
        runTest {
            var chunks = 0
            exporter(pageSize = 1).invoke(ExportSink { chunks++ }, APP_VERSION).toList()
            val written = chunks

            for (failing in 1..written) {
                chunks = 0
                val emissions = mutableListOf<ExportProgress>()
                val sink = ExportSink { if (++chunks == failing) withTimeout(1) { awaitCancellation() } }

                val failure = runCatching {
                    exporter(pageSize = 1).invoke(sink, APP_VERSION).collect { emissions += it }
                }.exceptionOrNull()

                assertTrue("chunk $failing: got $failure", failure is TimeoutCancellationException)
                assertEquals("nothing may be written after the failure", failing, chunks)
                assertTrue(emissions.none { it is ExportProgress.Complete })
            }
        }

    @Test
    fun `a read that fails cancels the write in flight and ends the export with its error`() =
        runTest {
            val writeStarted = CompletableDeferred<Unit>()
            var writeCancelled = false
            var chunks = 0
            val sink = ExportSink {
                if (++chunks > 1) {
                    writeStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        writeCancelled = true
                    }
                }
            }
            val failing = object : BackupRepository by backup {
                override suspend fun readPage(
                    table: BackupTable,
                    offset: Int,
                    after: BackupRow?,
                    limit: Int,
                ): List<BackupRow> {
                    if (offset > 0) {
                        writeStarted.await()
                        throw IOException(UNREADABLE)
                    }
                    return backup.readPage(table, offset, after, limit)
                }
            }

            val failure = runCatching {
                exporter(failing, pageSize = 1).invoke(sink, APP_VERSION).toList()
            }.exceptionOrNull()

            assertEquals(UNREADABLE, failure?.message)
            assertTrue("the write outlived the export", writeCancelled)
            assertFalse(backup.inReadTransaction)
        }

    @Test
    fun `cancelling an export cancels the write in flight and frees the lock`() =
        runTest {
            val writeStarted = CompletableDeferred<Unit>()
            var writeCancelled = false
            var chunks = 0
            val sink = ExportSink {
                if (++chunks > 1) {
                    writeStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        writeCancelled = true
                    }
                }
            }
            val export = launch { exporter(pageSize = 1).invoke(sink, APP_VERSION).collect() }
            writeStarted.await()

            export.cancelAndJoin()

            assertTrue("the write outlived the export", writeCancelled)
            assertFalse(backup.inReadTransaction)
            assertTrue(lock.exclusively { true })
        }

    @Test
    fun `an export waits for whatever holds the backup lock`() =
        runTest {
            val holding = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val holder = launch {
                lock.exclusively {
                    holding.complete(Unit)
                    release.await()
                }
            }
            holding.await()

            val export = async { exporter().invoke(ExportSink { }, APP_VERSION).toList() }
            repeat(YIELDS) { yield() }

            assertTrue("nothing may be read while the lock is held", backup.pageRequests.isEmpty())

            release.complete(Unit)
            holder.join()

            assertTrue(export.await().last() is ExportProgress.Complete)
        }

    @Test
    fun `a page size of zero is refused at construction`() {
        val failure = runCatching { exporter(pageSize = 0) }.exceptionOrNull()

        assertTrue("expected the page size to be validated, got $failure", failure is IllegalArgumentException)
    }

    private fun exporter(
        repository: BackupRepository = backup,
        pageSize: Int = ExportUseCase.DEFAULT_PAGE_SIZE,
        encoder: CoroutineDispatcher = Dispatchers.Default,
    ) = ExportUseCase(
        backupRepository = repository,
        userPreferencesRepository = preferences,
        clock = clock,
        pageSize = pageSize,
        lock = lock,
        encoder = encoder,
    )

    private fun emptyDocument() =
        ExportDocument(exportedAt = EXPORTED_AT, appVersion = APP_VERSION, preferences = samplePreferences())

    private companion object {
        const val EXPORTED_AT = 1_788_686_970_491L
        const val APP_VERSION = "1.0-debug"
        const val DISK_FULL = "no space left on device"
        const val UNREADABLE = "disk I/O error"
        const val SLOW_WRITE_MS = 1_000L

        /** The header, the first table's opening and its first row come before it. */
        const val FAILING_CHUNK = 4

        /** More than the handful of suspension points between an export starting and its first read. */
        const val YIELDS = 50
    }
}
