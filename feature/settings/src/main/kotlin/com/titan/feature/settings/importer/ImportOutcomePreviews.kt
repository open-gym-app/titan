package com.titan.feature.settings.importer

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.titan.core.domain.importer.HistoryImportError
import com.titan.core.domain.importer.HistoryImportReport
import com.titan.core.domain.importer.HistoryImportSource
import com.titan.core.domain.importer.ImportSkips
import com.titan.core.ui.preview.NamedStates

@Preview(name = "Import - report", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Preview(
    name = "Import - report, twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun ImportReportPreview() {
    PreviewScreen(ImportUiState(stage = ImportStage.Completed(HistoryImportSource.STRONG, SAMPLE_REPORT)))
}

/** Everything a report can say at once: duplicates, unusable entries and photos that failed. */
@Preview(name = "Import - report with skips", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP + 400)
@Composable
fun ImportReportWithSkipsPreview() {
    PreviewScreen(
        ImportUiState(
            stage = ImportStage.Completed(
                HistoryImportSource.HEVY,
                SAMPLE_REPORT.copy(
                    measurementsImported = 88,
                    photosImported = 38,
                    photosFailed = 2,
                    skipped = ImportSkips(
                        duplicateWorkouts = 14,
                        invalidSets = 3,
                        duplicateMeasurements = 2,
                        invalidPhotos = 1,
                    ),
                ),
            ),
        ),
    )
}

/** The same file run twice: everything was a duplicate, and nothing new was earned. */
@Preview(
    name = "Import - report of a re-run, dark",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun ImportReportRerunPreview() {
    PreviewScreen(
        ImportUiState(
            stage = ImportStage.Completed(
                HistoryImportSource.STRONG,
                HistoryImportReport(
                    workoutsImported = 0,
                    setsImported = 0,
                    exercisesMatched = 0,
                    exercisesCreated = 0,
                    templatesImported = 0,
                    measurementsImported = 0,
                    skipped = ImportSkips(duplicateWorkouts = 312),
                    recordsSet = 0,
                    xpEarned = 0,
                    achievementsUnlocked = 0,
                    questsCompleted = 0,
                    collectiblesFound = 0,
                ),
            ),
        ),
    )
}

internal class ImportEndingStates :
    NamedStates<ImportUiState>(
        "failed, not recognised" to ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.STRONG, HistoryImportError.NotRecognised),
        ),
        "failed, malformed" to ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.FITBOD, HistoryImportError.Malformed("row 4")),
        ),
        "failed, too large" to ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.JEFIT, HistoryImportError.TooLarge(limitBytes = 33_554_432)),
        ),
        "failed, unreadable" to ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.HEVY, HistoryImportError.Unreadable("revoked")),
        ),
        "failed, nothing to import" to ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.PLAIN_CSV, HistoryImportError.NothingToImport),
        ),
        "interrupted" to ImportUiState(stage = ImportStage.Interrupted(SAMPLE_REQUEST)),
        "stopped during photos" to ImportUiState(
            stage = ImportStage.Stopped(HistoryImportSource.HEVY, ImportStop.PHOTOS_SKIPPED),
        ),
    )

@Preview(name = "Import", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ImportEndingStatesPreview(@PreviewParameter(ImportEndingStates::class) state: ImportUiState) {
    PreviewScreen(state)
}

@Preview(
    name = "Import - failed, storage, dark",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun ImportFailedStoragePreview() {
    PreviewScreen(
        ImportUiState(
            stage = ImportStage.Failed(HistoryImportSource.STRONGLIFTS, HistoryImportError.StorageFailure("full")),
        ),
    )
}
