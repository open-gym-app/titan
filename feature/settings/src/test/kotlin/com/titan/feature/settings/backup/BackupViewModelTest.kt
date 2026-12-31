package com.titan.feature.settings.backup

import android.content.Context
import android.content.pm.ProviderInfo
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.backup.BackupDirectory
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.fake.RecordingBackgroundRestTimer
import com.titan.core.domain.fake.RecordingIdleSessionMonitor
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.SetAutoBackupEnabledUseCase
import com.titan.feature.settings.afterProcessDeath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

/** The backup ViewModel over the real use cases and real files. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val backend = BackupTestBackend()
    private val viewModels = ViewModelStore()
    private val created = mutableListOf<BackupViewModel>()

    /** Another app's documents provider. */
    private val documents: TestDocumentsProvider =
        Robolectric.setupContentProvider(TestDocumentsProvider::class.java, TestDocumentsProvider.AUTHORITY)

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() {
        viewModels.clear()
        runBlocking { created.forEach { it.viewModelScope.coroutineContext.job.join() } }
        Dispatchers.resetMain()
    }

    @Test
    fun `an export writes a document that decodes back`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport

            val succeeded = outcome as ExportOutcome.Succeeded
            val document = ExportFormat.decode(source(backupFile(succeeded.fileName)))
            assertTrue(
                "the export should be a readable document, was $document",
                document is ExportFormat.Decoded.Success,
            )
            assertEquals(APP_VERSION, (document as ExportFormat.Decoded.Success).document.appVersion)
        }

    @Test
    fun `the file is named for the moment it was taken`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport

            assertEquals("titan-backup-2026-09-06-1229.json", (outcome as ExportOutcome.Succeeded).fileName)
        }

    @Test
    fun `the share is pointed at the file the export wrote`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport as ExportOutcome.Succeeded

            val shared = viewModel.exportedFile(outcome.fileName)
            assertEquals(backupFile(outcome.fileName), shared)
            assertTrue("$shared should exist", shared.isFile)
        }

    @Test
    fun `the share finds the export after the directory moves to the other root`() =
        runTest {
            val external = File(requireNotNull(context.getExternalFilesDir(null)), BackupDirectory.NAME)
            var current = backupDirectory.resolve()
            val moving = object : BackupDirectory {
                override fun resolve(): File = current

                override fun everyDirectory(): List<File> =
                    listOf(current, external, backupDirectory.resolve()).distinct()
            }
            val viewModel = viewModel(directory = moving)
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport as ExportOutcome.Succeeded
            current = external

            val shared = viewModel.exportedFile(outcome.fileName)
            assertEquals(backupFile(outcome.fileName), shared)
            assertTrue("$shared should exist", shared.isFile)
        }

    @Test
    fun `a finished export reports what it wrote`() =
        runTest {
            backend.seedOneSession()
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport

            assertTrue((outcome as ExportOutcome.Succeeded).rowsWritten > 0)
            assertTrue(outcome.isRestorable)
        }

    @Test
    fun `an export too large to restore says so`() =
        runTest {
            backend.seedTooMuchToRestore()
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val outcome = viewModel.uiState.first { it.lastExport != null }.lastExport

            assertFalse((outcome as ExportOutcome.Succeeded).isRestorable)
        }

    @Test
    fun `a copy writes the exported document to the chosen destination`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport
            val destination = File(temporaryFolder, "somewhere-the-user-can-find-it.json")

            viewModel.onEvent(BackupEvent.SaveDestinationChosen(Uri.fromFile(destination).toString()))
            val outcome = viewModel.uiState.first { it.lastSave != null }.lastSave

            assertEquals(SaveOutcome.Succeeded, outcome)
            assertEquals(
                backupFile((exported as ExportOutcome.Succeeded).fileName).readText(),
                destination.readText(),
            )
        }

    @Test
    fun `a copy over an existing file truncates it`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            val destination = File(temporaryFolder, "already-there.json")
            destination.writeText("x".repeat(LONGER_THAN_ANY_BACKUP))

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport
            viewModel.onEvent(BackupEvent.SaveDestinationChosen(Uri.fromFile(destination).toString()))
            viewModel.uiState.first { it.lastSave != null }

            assertEquals(
                backupFile((exported as ExportOutcome.Succeeded).fileName).readText(),
                destination.readText(),
            )
        }

    @Test
    fun `a copy that cannot be written reports a failure and leaves the export alone`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport

            viewModel.onEvent(BackupEvent.SaveDestinationChosen(Uri.fromFile(temporaryFolder).toString()))
            val state = viewModel.uiState.first { it.lastSave != null }

            assertEquals(SaveOutcome.Failed, state.lastSave)
            assertEquals(exported, state.lastExport)
            assertEquals(BackupPhase.Idle, state.phase)
        }

    @Test
    fun `a destination picked before any export copies nothing`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            val destination = File(temporaryFolder, "nothing-to-put-here.json")
            viewModel.onEvent(BackupEvent.SaveDestinationChosen(Uri.fromFile(destination).toString()))

            assertNull(viewModel.uiState.value.lastSave)
            assertEquals(false, destination.exists())
        }

    @Test
    fun `a finished export leaves no scratch file`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            viewModel.uiState.first { it.lastExport != null }

            val leftovers = backupDirectory.resolve().listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
            assertEquals(emptyList<File>(), leftovers)
        }

    @Test
    fun `an export ends with the screen idle again`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val state = viewModel.uiState.first { it.lastExport != null }

            assertEquals(BackupPhase.Idle, state.phase)
            assertTrue(!state.isBusy)
        }

    @Test
    fun `a picked file waits for the confirmation`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen(SOME_URI))

            assertEquals(SOME_URI, viewModel.uiState.value.pendingRestoreUri)
            assertEquals(BackupPhase.Idle, viewModel.uiState.value.phase)
            assertNull(viewModel.uiState.value.lastRestore)
        }

    @Test
    fun `dismissing the confirmation forgets the file`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen(SOME_URI))
            viewModel.onEvent(BackupEvent.RestoreDismissed)

            assertNull(viewModel.uiState.value.pendingRestoreUri)
            assertNull(viewModel.uiState.value.lastRestore)
        }

    @Test
    fun `confirming with no file picked does nothing`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreConfirmed)

            assertEquals(BackupPhase.Idle, viewModel.uiState.value.phase)
            assertNull(viewModel.uiState.value.lastRestore)
        }

    @Test
    fun `a device restores from a file it exported itself`() =
        runTest {
            backend.seedOneSession()
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport as ExportOutcome.Succeeded
            backend.wipe()

            restore(viewModel, backupFile(exported.fileName))
            val outcome = viewModel.uiState.first { it.lastRestore != null }.lastRestore

            assertEquals(RestoreOutcome.Succeeded(rowsRestored = exported.rowsWritten), outcome)
            assertEquals(1, backend.sessionCount())
        }

    @Test
    fun `a document from a newer version is refused with its own error`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport as ExportOutcome.Succeeded
            val file = backupFile(exported.fileName)
            file.writeText(
                file.readText().replace(
                    "\"schema_version\":${ExportDocument.SCHEMA_VERSION}",
                    "\"schema_version\":${ExportDocument.SCHEMA_VERSION + 1}",
                ),
            )

            restore(viewModel, file)
            val outcome = viewModel.uiState.first { it.lastRestore != null }.lastRestore

            assertEquals(
                RestoreOutcome.Failed(
                    ImportError.UnsupportedSchemaVersion(
                        found = ExportDocument.SCHEMA_VERSION + 1,
                        supported = ExportDocument.SCHEMA_VERSION,
                    ),
                ),
                outcome,
            )
        }

    @Test
    fun `a file that is not a backup is refused as malformed`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "not-a-backup.json")
            file.writeText("{ this is not a backup")

            restore(viewModel, file)
            val outcome = viewModel.uiState.first { it.lastRestore != null }.lastRestore

            assertTrue("was $outcome", (outcome as RestoreOutcome.Failed).error is ImportError.MalformedJson)
        }

    @Test
    fun `a file that cannot be read is reported as an IO failure`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            restore(viewModel, File(backupDirectory.resolve(), "gone.json"))
            val outcome = viewModel.uiState.first { it.lastRestore != null }.lastRestore

            assertTrue("was $outcome", (outcome as RestoreOutcome.Failed).error is ImportError.IoFailure)
        }

    @Test
    fun `a refused restore changes nothing and leaves the screen idle`() =
        runTest {
            backend.seedOneSession()
            val viewModel = viewModel()
            collect(viewModel)
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "broken.json")
            file.writeText("nonsense")

            restore(viewModel, file)
            val state = viewModel.uiState.first { it.lastRestore != null }

            assertEquals(1, backend.sessionCount())
            assertEquals(BackupPhase.Idle, state.phase)
            assertTrue(!state.isBusy)
        }

    @Test
    fun `a picked document is named in the confirmation`() =
        runTest {
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "any.json").apply { writeText("{}") }
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(
                BackupEvent.RestoreFileChosen(documents.serve(file, "titan-backup-2026-09-06.json").toString()),
            )

            val named = viewModel.uiState.first { it.pendingRestoreName != null }
            assertEquals("titan-backup-2026-09-06.json", named.pendingRestoreName)
        }

    @Test
    fun `a document whose provider gives no name is named by its URI`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen(SOME_URI))

            assertEquals(
                "titan-backup.json",
                viewModel.uiState.first { it.pendingRestoreName != null }.pendingRestoreName,
            )
        }

    @Test
    fun `a file path is refused without opening the confirmation`() =
        runTest {
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "local.json").apply { writeText("{}") }
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen(Uri.fromFile(file).toString()))

            assertRefusedLocation(viewModel)
        }

    @Test
    fun `a document the app's own provider serves is refused`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(
                BackupEvent.RestoreFileChosen("content://${context.packageName}.fileprovider/backups/x.json"),
            )

            assertRefusedLocation(viewModel)
        }

    @Test
    fun `the app's own authority behind a user prefix is refused`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen("content://10@${context.packageName}.fileprovider/x.json"))

            assertRefusedLocation(viewModel)
        }

    @Test
    fun `a provider of the app's own under another authority is refused`() =
        runTest {
            shadowOf(context.packageManager).addOrUpdateProvider(
                ProviderInfo().apply {
                    authority = ALIASED_AUTHORITY
                    packageName = context.packageName
                    name = "com.titan.AliasedProvider"
                },
            )
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.RestoreFileChosen("content://$ALIASED_AUTHORITY/backups/x.json"))

            assertRefusedLocation(viewModel)
        }

    @Test
    fun `a refused location restored from saved state is refused at the confirmation`() =
        runTest {
            backend.seedOneSession()
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "local.json").apply { writeText("{}") }
            val served = documents.serve(file).toString()
            val savedState = SavedStateHandle()
            viewModel(savedState).onEvent(BackupEvent.RestoreFileChosen(served))
            val tampered = savedState.afterProcessDeath().apply {
                val key = keys().single()
                set(key, get<String>(key)!!.replace(served, Uri.fromFile(file).toString()))
            }

            val restored = viewModel(tampered)
            collect(restored)
            restored.onEvent(BackupEvent.RestoreConfirmed)
            val outcome = restored.uiState.first { it.lastRestore != null }.lastRestore

            assertTrue("was $outcome", (outcome as RestoreOutcome.Failed).error is ImportError.IoFailure)
            assertEquals(1, backend.sessionCount())
        }

    @Test
    fun `the picked name survives process death with the file`() =
        runTest {
            val file = File(backupDirectory.resolve().apply { mkdirs() }, "any.json").apply { writeText("{}") }
            val savedState = SavedStateHandle()
            val first = viewModel(savedState)
            collect(first)
            first.onEvent(BackupEvent.RestoreFileChosen(documents.serve(file, "mine.json").toString()))
            first.uiState.first { it.pendingRestoreName != null }

            val restored = viewModel(savedState.afterProcessDeath())
            collect(restored)

            assertEquals("mine.json", restored.uiState.first { it.pendingRestoreUri != null }.pendingRestoreName)
        }

    @Test
    fun `a restore re-syncs the reminder alarms`() =
        runTest {
            backend.seedOneSession()
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            val exported = viewModel.uiState.first { it.lastExport != null }.lastExport as ExportOutcome.Succeeded

            restore(viewModel, backupFile(exported.fileName))
            viewModel.uiState.first { it.lastRestore != null }

            assertEquals(1, backend.reminders.syncs)
        }

    @Test
    fun `a plain name is drawn as it is`() {
        assertEquals("titan-backup-2026-09-06-1432.json", displayableDocumentName("titan-backup-2026-09-06-1432.json"))
    }

    @Test
    fun `direction overrides and control characters are dropped`() {
        assertEquals("titannosj.exe", displayableDocumentName("titan\u202Enosj.exe"))
        assertEquals("ab.json", displayableDocumentName("a\u0000b\n.json"))
    }

    @Test
    fun `format characters outside the basic plane and lone surrogates are dropped`() {
        assertEquals("ab.json", displayableDocumentName("a󠁁b\uD800.json"))
        assertEquals("💪.json", displayableDocumentName("💪.json"))
    }

    @Test
    fun `a name with nothing drawable left is no name`() {
        assertNull(displayableDocumentName("\u200E\u202E  "))
        assertNull(displayableDocumentName(null))
    }

    @Test
    fun `a long name is cut short with an ellipsis, never through a surrogate pair`() {
        val long = "a".repeat(MAX_DOCUMENT_NAME_LENGTH - 2) + "\uD83D\uDCAA" + "b".repeat(20)

        val drawn = displayableDocumentName(long)!!

        assertEquals(MAX_DOCUMENT_NAME_LENGTH - 1, drawn.length)
        assertTrue(drawn, drawn.endsWith("a…"))
    }

    @Test
    fun `dismissing an outcome clears both of them`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))
            viewModel.uiState.first { it.lastExport != null }

            viewModel.onEvent(BackupEvent.OutcomeDismissed)

            val dismissed = viewModel.uiState.first { it.lastExport == null && it.lastRestore == null }
            assertNull(dismissed.lastExport)
            assertNull(dismissed.lastRestore)
        }

    @Test
    fun `turning the schedule on stores the flag and enqueues the work`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.onEvent(BackupEvent.AutoBackupToggled(true))

            assertTrue(viewModel.uiState.first { it.autoBackup.enabled }.autoBackup.enabled)
            backend.scheduler.awaitSchedule()
            assertEquals(1, backend.scheduler.scheduleCount)
        }

    @Test
    fun `turning it off cancels the work`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.AutoBackupToggled(true))
            viewModel.uiState.first { it.autoBackup.enabled }
            backend.scheduler.awaitSchedule()

            viewModel.onEvent(BackupEvent.AutoBackupToggled(false))

            assertEquals(false, viewModel.uiState.first { !it.autoBackup.enabled }.autoBackup.enabled)
            backend.scheduler.awaitCancel()
            assertEquals(1, backend.scheduler.cancelCount)
        }

    @Test
    fun `a run recorded by the worker reaches the state`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            backend.autoBackup.recordSuccess(LAST_BACKUP_AT, isRestorable = true)

            assertEquals(
                LAST_BACKUP_AT,
                viewModel.uiState.first { it.autoBackup.lastSuccessAt != null }.autoBackup.lastSuccessAt,
            )
        }

    @Test
    fun `a toggle that cannot be stored is reported and the schedule is left alone`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            backend.autoBackup.writesFail = true

            viewModel.onEvent(BackupEvent.AutoBackupToggled(true))
            val failed = viewModel.uiState.first { it.autoBackupSaveFailed }

            assertEquals(false, failed.autoBackup.enabled)
            assertEquals(0, backend.scheduler.scheduleCount)

            backend.autoBackup.writesFail = false
            viewModel.onEvent(BackupEvent.AutoBackupToggled(true))

            assertEquals(false, viewModel.uiState.first { it.autoBackup.enabled }.autoBackupSaveFailed)
        }

    @Test
    fun `the schedule can be changed while an export is running`() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.onEvent(BackupEvent.ExportRequested(APP_VERSION))

            viewModel.onEvent(BackupEvent.AutoBackupToggled(true))

            assertTrue(viewModel.uiState.first { it.autoBackup.enabled }.autoBackup.enabled)
        }

    @Test
    fun `the footprint is what the store says`() =
        runTest {
            backend.seedOneSession()
            val viewModel = viewModel()
            collect(viewModel)

            val footprint = viewModel.uiState.first { it.footprint.sessions > 0 }.footprint

            assertEquals(1, footprint.sessions)
            assertTrue("the database should have a measurable size", footprint.databaseBytes > 0)
            assertEquals(BackupTestBackend.SESSION_CREATED_AT, footprint.firstSessionAt)
        }

    /** Picks [file] and confirms. */
    private fun restore(
        viewModel: BackupViewModel,
        file: File,
    ) {
        viewModel.onEvent(BackupEvent.RestoreFileChosen(documents.serve(file).toString()))
        viewModel.onEvent(BackupEvent.RestoreConfirmed)
    }

    /** No confirmation, and a failure that says the file could not be read. */
    private suspend fun assertRefusedLocation(viewModel: BackupViewModel) {
        val state = viewModel.uiState.first { it.lastRestore != null }
        assertNull("no confirmation should open", state.pendingRestoreUri)
        assertTrue(
            "was ${state.lastRestore}",
            (state.lastRestore as RestoreOutcome.Failed).error is ImportError.IoFailure,
        )
        assertEquals(BackupPhase.Idle, state.phase)
    }

    private fun viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        directory: BackupDirectory = backupDirectory,
    ): BackupViewModel {
        val factory = viewModelFactory { initializer { newViewModel(savedState, directory) } }
        return ViewModelProvider.create(viewModels, factory)["backup-${created.size}", BackupViewModel::class]
            .also { created += it }
    }

    private fun newViewModel(
        savedState: SavedStateHandle,
        directory: BackupDirectory,
    ) = BackupViewModel(
        savedStateHandle = savedState,
        context = context,
        backupDirectory = directory,
        exportBackup = ExportUseCase(
            backupRepository = backend.backupRepository,
            userPreferencesRepository = backend.preferences,
        ),
        importBackup = ImportUseCase(
            backupRepository = backend.backupRepository,
            userPreferencesRepository = backend.preferences,
            inProgressSessionRepository = backend.draft,
            templateDraftRepository = backend.templateDraft,
            sessionStateRepository = backend.sessionState,
            backgroundRestTimer = RecordingBackgroundRestTimer(),
            idleSessionMonitor = RecordingIdleSessionMonitor(),
            reminderScheduler = backend.reminders,
        ),
        setAutoBackupEnabled = SetAutoBackupEnabledUseCase(
            autoBackupRepository = backend.autoBackup,
            scheduler = backend.scheduler,
        ),
        clock = { EXPORTED_AT },
        localDataRepository = backend.localDataRepository,
        autoBackupRepository = backend.autoBackup,
    )

    /** `uiState` is a `stateIn(WhileSubscribed)`. */
    private fun TestScope.collect(viewModel: BackupViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect { } }
    }

    private val backupDirectory = BackupDirectory { File(context.filesDir, BackupDirectory.NAME) }

    /** Somewhere to copy to that is not [backupDirectory]. */
    private val temporaryFolder: File get() = context.cacheDir

    private fun backupFile(name: String) = File(backupDirectory.resolve(), name)

    /** [file] as an [ImportSource]. */
    private fun source(file: File) = ImportSource { file.inputStream() }

    private companion object {

        const val APP_VERSION = "1.4.2-debug"

        /** 2026-09-06 14:29 UTC. */
        const val EXPORTED_AT = 1_788_697_774_000L

        const val SOME_URI = "content://downloads/titan-backup.json"

        /** Not under the application id, for a provider the package manager says is this app's. */
        const val ALIASED_AUTHORITY = "org.example.titan-alias"

        /** 2026-04-26, a day the auto-backup row can name. */
        const val LAST_BACKUP_AT = 1_777_161_600_000L

        /** Bigger than the document a seeded backend exports. */
        const val LONGER_THAN_ANY_BACKUP = 100_000
    }
}
