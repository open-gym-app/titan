package com.titan.core.data.worker

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.titan.core.data.backup.AppBackupDirectory
import com.titan.core.data.backup.AutoBackupFiles
import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.dumpEverything
import com.titan.core.data.db.dumpTable
import com.titan.core.data.db.seedEveryTable
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.data.repository.SessionStateRepositoryImpl
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.backup.toPayload
import com.titan.core.domain.fake.FakeAutoBackupRepository
import com.titan.core.domain.fake.FakeBackupRepository
import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeTemplateDraftRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.RecordingBackgroundRestTimer
import com.titan.core.domain.fake.RecordingIdleSessionMonitor
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.fake.oversizedDocument
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.ImportUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * The weekly job, end to end: a real export off a real (Robolectric) SQLite, into a real file, read back by the real
 * importer.
 */
class BackupWorkerTest : RoomTestBase() {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val backup by lazy { BackupRepositoryImpl(db, Dispatchers.Unconfined) }
    private val preferences = FakeUserPreferencesRepository()
    private val autoBackup = FakeAutoBackupRepository(enabled = true)
    private val files = AutoBackupFiles(AppBackupDirectory(context))

    /** Moved between runs. */
    private var now = FIRST_SUNDAY

    private val export by lazy {
        ExportUseCase(backupRepository = backup, userPreferencesRepository = preferences)
    }

    private val import by lazy {
        ImportUseCase(
            backupRepository = backup,
            userPreferencesRepository = preferences,
            inProgressSessionRepository = FakeInProgressSessionRepository(),
            templateDraftRepository = FakeTemplateDraftRepository(),
            sessionStateRepository = SessionStateRepositoryImpl(),
            backgroundRestTimer = RecordingBackgroundRestTimer(),
            idleSessionMonitor = RecordingIdleSessionMonitor(),
            reminderScheduler = RecordingReminderScheduler(),
        )
    }

    @Before
    fun emptyTheBackupDirectory() {
        files.directory.deleteRecursively()
    }

    @Test
    fun `a run writes a document the importer reads back`() =
        runBlocking {
            db.seedEveryTable()
            val before = db.dumpEverything()

            assertEquals(ListenableWorker.Result.success(), run())

            wipeEverything()
            val progress = import(source(backupFile())).toList()

            assertTrue(
                "the import refused the worker's own file: ${progress.last()}",
                progress.last() is ImportProgress.Complete,
            )
            BackupTable.entries.forEach { table ->
                assertEquals(
                    "${table.tableName} did not survive the round trip",
                    before.getValue(table),
                    db.dumpTable(table),
                )
            }
        }

    @Test
    fun `a run names its file for the day and records the success`() =
        runBlocking {
            run()

            assertEquals(listOf("titan-auto-2026-04-26.json"), files.existing().map { it.name })
            assertEquals(FIRST_SUNDAY, autoBackup.current.lastSuccessAt)
            assertNull(autoBackup.current.lastFailureAt)
        }

    @Test
    fun `a run records whether a restore can read its file`() =
        runBlocking {
            run()
            assertTrue(autoBackup.current.isLastRestorable)

            worker(export = ExportUseCase(FakeBackupRepository(oversizedDocument()), preferences)).doWork()

            assertTrue(backupFile().length() > ExportFormat.MAX_DOCUMENT_BYTES)
            assertFalse(autoBackup.current.isLastRestorable)
        }

    @Test
    fun `a finished run leaves no scratch file behind`() =
        runBlocking {
            run()

            assertEquals(
                emptyList<String>(),
                files.directory.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".tmp") },
            )
        }

    @Test
    fun `a fourth run leaves only the three most recent backups`() =
        runBlocking {
            repeat(RUNS) { week ->
                now = FIRST_SUNDAY + week * WEEK_MILLIS
                run()
            }

            assertEquals(
                listOf(
                    "titan-auto-2026-05-17.json",
                    "titan-auto-2026-05-10.json",
                    "titan-auto-2026-05-03.json",
                ),
                files.existing().map { it.name },
            )
        }

    @Test
    fun `a run keeps the backup it wrote when three others carry later dates`() =
        runBlocking {
            repeat(RUNS) { week ->
                now = FIRST_SUNDAY + (week + 1) * WEEK_MILLIS
                run()
            }
            now = FIRST_SUNDAY

            run()

            assertEquals(
                listOf(
                    "titan-auto-2026-05-24.json",
                    "titan-auto-2026-05-17.json",
                    "titan-auto-2026-04-26.json",
                ),
                files.existing().map { it.name },
            )
        }

    @Test
    fun `retention leaves the manual exports alone`() =
        runBlocking {
            files.directory.mkdirs()
            val manual = File(files.directory, "titan-backup-2026-01-01-0900.json").apply { writeText("{}") }

            repeat(RUNS) { week ->
                now = FIRST_SUNDAY + week * WEEK_MILLIS
                run()
            }

            assertTrue("a manual export was pruned", manual.exists())
        }

    @Test
    fun `a run with the toggle off writes nothing and does not fail`() =
        runBlocking {
            autoBackup.setEnabled(false)

            assertEquals(ListenableWorker.Result.success(), run())

            assertEquals(emptyList<String>(), files.existing().map { it.name })
            assertNull(autoBackup.current.lastSuccessAt)
        }

    @Test
    fun `a run that cannot read the toggle retries rather than skipping the week`() =
        runBlocking {
            autoBackup.readsFail = true

            assertEquals(ListenableWorker.Result.retry(), run())

            assertEquals(emptyList<String>(), files.existing().map { it.name })
            assertNull(autoBackup.current.lastSuccessAt)
        }

    @Test
    fun `a toggle that stays unreadable is reported after the retries`() =
        runBlocking {
            autoBackup.readsFail = true

            assertEquals(ListenableWorker.Result.failure(), run(runAttemptCount = LAST_ATTEMPT))

            assertEquals(FIRST_SUNDAY, autoBackup.current.lastFailureAt)
            assertTrue(autoBackup.current.hasFailed)
        }

    @Test
    fun `a run that cannot write asks to be retried`() =
        runBlocking {
            blockTheBackupDirectory()

            assertEquals(ListenableWorker.Result.retry(), run())

            assertNull(autoBackup.current.lastFailureAt)
            assertFalse(autoBackup.current.hasFailed)
        }

    @Test
    fun `the last attempt records the failure and stops`() =
        runBlocking {
            blockTheBackupDirectory()

            assertEquals(ListenableWorker.Result.failure(), run(runAttemptCount = LAST_ATTEMPT))

            assertEquals(FIRST_SUNDAY, autoBackup.current.lastFailureAt)
            assertTrue(autoBackup.current.hasFailed)
        }

    @Test
    fun `a failed run leaves nothing a restore could pick up`() =
        runBlocking {
            db.seedEveryTable()
            blockTheBackupDirectory()

            run(runAttemptCount = LAST_ATTEMPT)

            assertEquals(emptyList<String>(), files.existing().map { it.name })
            assertNull(autoBackup.current.lastSuccessAt)
        }

    @Test
    fun `neither a success nor a failure posts a notification`() =
        runBlocking {
            run()
            blockTheBackupDirectory()
            run(runAttemptCount = LAST_ATTEMPT)

            val notifications = context.getSystemService(NotificationManager::class.java).activeNotifications
            assertEquals(emptyList<String>(), notifications.orEmpty().map { it.packageName })
        }

    private suspend fun run(runAttemptCount: Int = 0): ListenableWorker.Result = worker(runAttemptCount).doWork()

    private fun worker(
        runAttemptCount: Int = 0,
        export: ExportUseCase = this.export,
    ): BackupWorker =
        TestListenableWorkerBuilder<BackupWorker>(context)
            .setRunAttemptCount(runAttemptCount)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker =
                        BackupWorker(
                            appContext = appContext,
                            parameters = workerParameters,
                            exportBackup = export,
                            autoBackupRepository = autoBackup,
                            files = files,
                            clock = Clock { now },
                            ioDispatcher = Dispatchers.Unconfined,
                        )
                },
            )
            .build()

    /** A file where the directory should be, which is every storage failure at once. */
    private fun blockTheBackupDirectory() {
        files.directory.deleteRecursively()
        files.directory.parentFile?.mkdirs()
        files.directory.writeText("not a directory")
    }

    private fun backupFile(): File = files.existing().single()

    private fun source(file: File) = ImportSource { file.inputStream() }

    /** Empties the database through the same transaction an import uses, with an empty document. */
    private suspend fun wipeEverything() {
        backup.replaceAll(
            ExportDocument(
                exportedAt = now,
                appVersion = "",
                preferences = preferences.observe().first().toPayload(),
            ),
        ) { _, _ -> }
    }

    private companion object {

        /** 2026-04-26 00:00 UTC — tests run pinned to UTC. */
        const val FIRST_SUNDAY = 1_777_161_600_000L

        const val WEEK_MILLIS = 7 * 24 * 60 * 60 * 1000L

        /** One more than are kept. */
        const val RUNS = BackupWorker.KEPT_BACKUPS + 1

        /** `runAttemptCount` on the final attempt, counting from zero. */
        const val LAST_ATTEMPT = BackupWorker.MAX_RUN_ATTEMPTS - 1
    }
}
