package com.titan.feature.settings.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.backup.BackupDirectory
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ExportSink
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.repository.AutoBackupRepository
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.SetAutoBackupEnabledUseCase
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** The backup screen's state, and the four operations behind it. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @param:ApplicationContext private val context: Context,
    private val backupDirectory: BackupDirectory,
    private val exportBackup: ExportUseCase,
    private val importBackup: ImportUseCase,
    private val setAutoBackupEnabled: SetAutoBackupEnabledUseCase,
    private val clock: Clock,
    localDataRepository: LocalDataRepository,
    autoBackupRepository: AutoBackupRepository,
) : ViewModel() {

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }

    /** One toggle write at a time, in the order the taps arrived. */
    private val autoBackupWrites = Mutex()

    val uiState: StateFlow<BackupUiState> = combine(
        localDataRepository.observeFootprint(),
        autoBackupRepository.observe(),
        screenState,
    ) { footprint, autoBackup, screen ->
        BackupUiState(
            footprint = footprint,
            phase = screen.phase,
            autoBackup = autoBackup,
            autoBackupSaveFailed = screen.autoBackupSaveFailed,
            pendingRestoreUri = screen.pendingRestoreUri,
            pendingRestoreName = screen.pendingRestoreName,
            lastExport = screen.lastExport,
            lastRestore = screen.lastRestore,
            lastSave = screen.lastSave,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = BackupUiState(),
    )

    fun onEvent(event: BackupEvent) {
        when (event) {
            is BackupEvent.ExportRequested -> export(event.appVersion)

            is BackupEvent.RestoreFileChosen -> choose(event.uri)

            BackupEvent.RestoreDismissed -> screenState.update {
                it.copy(pendingRestoreUri = null, pendingRestoreName = null)
            }

            BackupEvent.RestoreConfirmed -> restore()

            is BackupEvent.AutoBackupToggled -> setAutoBackup(event.enabled)

            is BackupEvent.SaveDestinationChosen -> saveCopy(event.uri)

            BackupEvent.OutcomeDismissed -> screenState.update {
                it.copy(lastExport = null, lastRestore = null, lastSave = null)
            }
        }
    }

    /** Writes the whole device into a new file under [backupDirectory]. */
    private fun export(appVersion: String) {
        if (screenState.value.phase != BackupPhase.Idle) return
        screenState.update {
            it.copy(
                phase = BackupPhase.Exporting(0, 0),
                lastExport = null,
                lastRestore = null,
                lastSave = null,
            )
        }

        viewModelScope.launch {
            val outcome = runCatching { writeExport(appVersion) }.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                ExportOutcome.Failed
            }
            screenState.update { it.copy(phase = BackupPhase.Idle, lastExport = outcome) }
        }
    }

    /** The export itself: scratch file, stream, sync, rename. Throws on any storage failure. */
    private suspend fun writeExport(appVersion: String): ExportOutcome {
        val name = fileName()

        return withContext(Dispatchers.IO) {
            val destination = File(backupDirectory.resolve(), name)
            val scratch = File(destination.path + SCRATCH_SUFFIX)
            var rowsWritten = 0L
            runCatching {
                scratch.parentFile?.mkdirs()
                FileOutputStream(scratch).use { out ->
                    val writer = out.bufferedWriter()
                    exportBackup(ExportSink { chunk -> writer.write(chunk) }, appVersion).collect { progress ->
                        rowsWritten = progress.rowsWritten
                        screenState.update {
                            it.copy(
                                phase = BackupPhase.Exporting(
                                    rowsWritten = progress.rowsWritten,
                                    rowsTotal = progress.rowsTotal,
                                ),
                            )
                        }
                    }
                    writer.flush()
                    out.fd.sync()
                }
                if (!scratch.renameTo(destination)) throw IOException("could not move ${scratch.name} into place")
                ExportOutcome.Succeeded(
                    fileName = destination.name,
                    rowsWritten = rowsWritten,
                    isRestorable = ExportFormat.isRestorable(destination.length()),
                )
            }.onFailure {
                scratch.delete()
            }.getOrThrow()
        }
    }

    /** Turns the weekly automatic backup on or off. */
    private fun setAutoBackup(enabled: Boolean) {
        screenState.update { it.copy(autoBackupSaveFailed = false) }

        viewModelScope.launch {
            val failed = runCatching {
                autoBackupWrites.withLock { withContext(Dispatchers.IO) { setAutoBackupEnabled(enabled) } }
            }.fold(
                onSuccess = { false },
                onFailure = { failure ->
                    if (failure is CancellationException) throw failure
                    true
                },
            )
            screenState.update { it.copy(autoBackupSaveFailed = failed) }
        }
    }

    /** Copies the last export to the document the user picked, byte for byte. */
    private fun saveCopy(destination: String) {
        val fileName = (screenState.value.lastExport as? ExportOutcome.Succeeded)?.fileName ?: return
        if (screenState.value.phase != BackupPhase.Idle) return
        screenState.update { it.copy(phase = BackupPhase.Saving, lastSave = null) }

        viewModelScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) { copyInto(exportedFile(fileName), Uri.parse(destination)) }
                SaveOutcome.Succeeded
            }.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                SaveOutcome.Failed
            }
            screenState.update { it.copy(phase = BackupPhase.Idle, lastSave = outcome) }
        }
    }

    /** Streams [source] into [destination], truncating whatever the picker created there. */
    private fun copyInto(
        source: File,
        destination: Uri,
    ) {
        val sink = context.contentResolver.openOutputStream(destination, TRUNCATING_WRITE)
            ?: throw IOException("nothing to write at $destination")
        sink.use { output -> source.inputStream().use { input -> input.copyTo(output) } }
    }

    /** Holds [uri] for the confirmation, or refuses it if it is not somewhere a backup can come from. */
    private fun choose(uri: String) {
        val document = Uri.parse(uri)
        if (!isRestorableByName(document)) {
            screenState.update { it.refusing(uri) }
            return
        }
        screenState.update { it.copy(pendingRestoreUri = uri, pendingRestoreName = null) }

        viewModelScope.launch {
            if (withContext(Dispatchers.IO) { isServedByThisApp(document) }) {
                screenState.update { if (it.pendingRestoreUri == uri) it.refusing(uri) else it }
                return@launch
            }
            val name = runCatching { withContext(Dispatchers.IO) { displayNameOf(document) } }.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                null
            }
            screenState.update { if (it.pendingRestoreUri == uri) it.copy(pendingRestoreName = name) else it }
        }
    }

    /** This state with [uri] refused as a place to restore from, and no confirmation open. */
    private fun ScreenState.refusing(uri: String) =
        copy(
            pendingRestoreUri = null,
            pendingRestoreName = null,
            lastExport = null,
            lastRestore = RestoreOutcome.Failed(ImportError.IoFailure(refusedLocation(uri))),
            lastSave = null,
        )

    /** Whether [document] is a place a restore may read from: a `content://` URI that another app's provider serves. */
    private fun isRestorable(document: Uri): Boolean = isRestorableByName(document) && !isServedByThisApp(document)

    /**
     * The half of [isRestorable] the URI's text decides: a `content://` scheme and an authority that is not under the
     * application id.
     */
    private fun isRestorableByName(document: Uri): Boolean {
        if (document.scheme != ContentResolver.SCHEME_CONTENT) return false
        val authority = authorityOf(document) ?: return false
        val own = context.packageName
        return authority != own && !authority.startsWith("$own.")
    }

    /**
     * The half of [isRestorable] only the package manager can answer: whether the provider behind [document]'s
     * authority belongs to this app.
     */
    private fun isServedByThisApp(document: Uri): Boolean {
        val authority = authorityOf(document) ?: return false
        val provider = runCatching { context.packageManager.resolveContentProvider(authority, 0) }.getOrNull()
        return provider?.packageName == context.packageName
    }

    /** [document]'s authority without a cross-profile `<user>@` prefix, or null if it has none. */
    private fun authorityOf(document: Uri): String? =
        document.authority?.substringAfterLast('@')?.takeIf { it.isNotEmpty() }

    /**
     * What the provider calls [document], made safe to draw — or its last path segment if the provider does not say, or
     * null if neither leaves anything to show.
     */
    private fun displayNameOf(document: Uri): String? {
        val provided = context.contentResolver
            .query(document, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        return displayableDocumentName(provided ?: document.lastPathSegment)
    }

    /** Replaces everything on the device with the confirmed document. */
    private fun restore() {
        val uri = screenState.value.pendingRestoreUri ?: return
        if (screenState.value.phase != BackupPhase.Idle) return
        screenState.update {
            it.copy(
                phase = BackupPhase.Validating,
                pendingRestoreUri = null,
                lastExport = null,
                lastRestore = null,
                lastSave = null,
            )
        }

        viewModelScope.launch {
            val outcome = runCatching {
                withContext(Dispatchers.IO) { runImport(documentAt(uri)) }
            }.getOrElse { failure ->
                if (failure is CancellationException) throw failure
                RestoreOutcome.Failed(ImportError.IoFailure(failure.message.orEmpty()))
            }
            screenState.update { it.copy(phase = BackupPhase.Idle, pendingRestoreName = null, lastRestore = outcome) }
        }
    }

    /** Collects the import, mirroring its progress into [BackupPhase] and keeping the terminal one. */
    private suspend fun runImport(document: ImportSource): RestoreOutcome {
        var terminal: ImportProgress? = null
        importBackup(document).collect { progress ->
            terminal = progress
            progress.toPhase()?.let { phase -> screenState.update { it.copy(phase = phase) } }
        }
        return when (val last = terminal) {
            is ImportProgress.Complete -> RestoreOutcome.Succeeded(rowsRestored = last.rowsWritten)
            is ImportProgress.Failed -> RestoreOutcome.Failed(last.error)
            else -> RestoreOutcome.Failed(ImportError.IoFailure("the import ended without an outcome"))
        }
    }

    /**
     * The chosen document as an [ImportSource]: a re-openable handle, never its text. A URI that resolves to nothing
     * throws, which `ExportFormat.decode` already reports as [ImportError.IoFailure] with the database untouched.
     */
    private fun documentAt(uri: String): ImportSource {
        val document = Uri.parse(uri)
        if (!isRestorable(document)) throw IOException(refusedLocation(uri))
        return ImportSource {
            context.contentResolver.openInputStream(document) ?: throw IOException("nothing to read at $uri")
        }
    }

    /** The export called [fileName], in the directory every backup is written to. */
    fun exportedFile(fileName: String): File =
        backupDirectory.everyDirectory().map { File(it, fileName) }.firstOrNull(File::isFile)
            ?: File(backupDirectory.resolve(), fileName)

    /**
     * `titan-backup-2026-09-06-1432.json`. The device's own zone, not UTC: the name is read by a human who knows when
     * they pressed the button.
     */
    private fun fileName(): String {
        val stamp = FILE_NAME_FORMAT.format(Instant.ofEpochMilli(clock.nowMillis()).atZone(ZoneId.systemDefault()))
        return "$FILE_NAME_PREFIX$stamp$FILE_NAME_SUFFIX"
    }

    /** What the screen shows and what the store does not know about. */
    @Serializable
    private data class ScreenState(
        @Transient
        val phase: BackupPhase = BackupPhase.Idle,
        @Transient
        val autoBackupSaveFailed: Boolean = false,
        val pendingRestoreUri: String? = null,
        val pendingRestoreName: String? = null,
        @Transient
        val lastExport: ExportOutcome? = null,
        @Transient
        val lastRestore: RestoreOutcome? = null,
        @Transient
        val lastSave: SaveOutcome? = null,
    )

    private companion object {

        /** The reason recorded for a location [isRestorable] refuses. */
        private fun refusedLocation(uri: String) = "not a document another app provides: $uri"

        private val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds

        private const val FILE_NAME_PREFIX = "titan-backup-"
        private const val FILE_NAME_SUFFIX = ".json"

        /** `w` opens without truncating; the `t` is what replaces a document. */
        private const val TRUNCATING_WRITE = "wt"

        /** Appended to the finished name. */
        private const val SCRATCH_SUFFIX = ".tmp"

        private val FILE_NAME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm")
    }
}

/** [name] as the restore confirmation may draw it, or null if nothing drawable is left. */
internal fun displayableDocumentName(name: String?): String? {
    val visible = buildString {
        name.orEmpty().codePoints().forEach { codePoint ->
            if (Character.getType(codePoint).toByte() !in HIDDEN_CHARACTER_TYPES) appendCodePoint(codePoint)
        }
    }.trim()
    return when {
        visible.isEmpty() -> null
        visible.length <= MAX_DOCUMENT_NAME_LENGTH -> visible
        else -> visible.take(MAX_DOCUMENT_NAME_LENGTH - 1).removeSuffixIf { it.isHighSurrogate() }.trimEnd() + ELLIPSIS
    }
}

private fun String.removeSuffixIf(predicate: (Char) -> Boolean): String =
    if (isNotEmpty() && predicate(last())) dropLast(1) else this

/** Long enough for any name the export writes and most a user gives a copy; short enough to fit a dialog. */
internal const val MAX_DOCUMENT_NAME_LENGTH = 80

private const val ELLIPSIS = "…"

/** Control, format, the two separators and unpaired surrogates: characters that draw nothing, or draw something else. */
private val HIDDEN_CHARACTER_TYPES = setOf(
    Character.CONTROL,
    Character.FORMAT,
    Character.LINE_SEPARATOR,
    Character.PARAGRAPH_SEPARATOR,
    Character.SURROGATE,
)

/** The phase an import emission describes, or null for the two that end the run. */
private fun ImportProgress.toPhase(): BackupPhase? =
    when (this) {
        ImportProgress.Validating -> BackupPhase.Validating
        is ImportProgress.Writing -> BackupPhase.Importing(rowsWritten = rowsWritten, rowsTotal = rowsTotal)
        is ImportProgress.Complete, is ImportProgress.Failed -> null
    }
