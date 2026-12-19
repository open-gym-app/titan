package com.titan.feature.settings.importer

import androidx.compose.runtime.Immutable
import com.titan.core.domain.importer.HistoryImportError
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportReport
import com.titan.core.domain.importer.HistoryImportRequest
import com.titan.core.domain.importer.HistoryImportSource

/**
 * Everything the import screen draws, as one value.
 *
 * @param stage where the user is: choosing an app, reading its guide, or watching an import that is running or has
 *   ended.
 * @param pendingRequest a picked file waiting on the "a workout is in progress" question.
 * @param confirmingCancel whether the "stop the import?".
 */
@Immutable
data class ImportUiState(
    val stage: ImportStage = ImportStage.ChooseSource,
    val pendingRequest: HistoryImportRequest? = null,
    val confirmingCancel: Boolean = false,
)

/** Where the import screen is. */
sealed interface ImportStage {

    /** The worker has not answered yet. */
    data object Loading : ImportStage

    /** The list of apps to import from. */
    data object ChooseSource : ImportStage

    /** How to get the file out of [source], and the button that picks it. */
    data class Guide(val source: HistoryImportSource) : ImportStage

    /**
     * An import is running.
     *
     * @property progress [HistoryImportProgress.Reading], [HistoryImportProgress.Writing] or
     *   [HistoryImportProgress.StoringPhotos].
     */
    data class Running(
        val source: HistoryImportSource,
        val progress: HistoryImportProgress,
    ) : ImportStage

    /** The import finished; [report] says what it wrote, left out and earned. */
    data class Completed(
        val source: HistoryImportSource,
        val report: HistoryImportReport,
    ) : ImportStage

    /** Nothing was imported. */
    data class Failed(
        val source: HistoryImportSource,
        val error: HistoryImportError,
    ) : ImportStage

    /** The system stopped the last import before it finished. */
    data class Interrupted(val request: HistoryImportRequest) : ImportStage

    /** The user stopped the import; [stop] says what that cost. */
    data class Stopped(
        val source: HistoryImportSource,
        val stop: ImportStop,
    ) : ImportStage
}

/** What stopping an import cost, which depends on when it was stopped. */
enum class ImportStop {

    /** Stopped while reading or writing the history: the transaction rolled back, nothing landed. */
    NOTHING_IMPORTED,

    /** Stopped while storing photos: the history had already committed; only photos were skipped. */
    PHOTOS_SKIPPED,

    /** Stopped from the notification, or by a screen that is gone. */
    UNKNOWN,
}
