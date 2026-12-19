package com.titan.feature.settings.importer

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportReport
import com.titan.core.domain.importer.HistoryImportRequest
import com.titan.core.domain.importer.HistoryImportSource
import com.titan.core.domain.importer.ImportSkips
import com.titan.core.ui.preview.NamedStates
import com.titan.core.ui.theme.TitanTheme

/** Tall enough for the longest stage — a report with every block — to be captured whole. */
internal const val FULL_SCREEN_HEIGHT_DP = 1200

internal val SAMPLE_REQUEST = HistoryImportRequest(HistoryImportSource.STRONG, "content://downloads/strong.csv")

internal val SAMPLE_REPORT = HistoryImportReport(
    workoutsImported = 312,
    setsImported = 9_840,
    exercisesMatched = 41,
    exercisesCreated = 6,
    templatesImported = 0,
    measurementsImported = 0,
    skipped = ImportSkips(),
    recordsSet = 140,
    xpEarned = 48_250,
    achievementsUnlocked = 11,
    questsCompleted = 23,
    collectiblesFound = 7,
)

@Composable
internal fun PreviewScreen(state: ImportUiState) {
    TitanTheme {
        ImportScreen(
            state = state,
            onEvent = {},
            onBack = {},
            onChooseFile = {},
            onOpenFormat = {},
            onOpenExerciseLibrary = {},
        )
    }
}

@Preview(name = "Import - choose an app", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Preview(
    name = "Import - choose an app, twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun ImportChooseSourcePreview() {
    PreviewScreen(ImportUiState(stage = ImportStage.ChooseSource))
}

internal class ImportStepStates :
    NamedStates<ImportUiState>(
        "Strong guide" to ImportUiState(stage = ImportStage.Guide(HistoryImportSource.STRONG)),
        // Plain CSV, whose guide is the format and a link to its specification.
        "plain CSV guide" to ImportUiState(stage = ImportStage.Guide(HistoryImportSource.PLAIN_CSV)),
        "reading" to ImportUiState(
            stage = ImportStage.Running(HistoryImportSource.STRONG, HistoryImportProgress.Reading),
        ),
        "writing" to ImportUiState(
            stage = ImportStage.Running(
                HistoryImportSource.HEVY,
                HistoryImportProgress.Writing(workoutsWritten = 1_204, workoutsTotal = 3_120),
            ),
        ),
    )

@Preview(name = "Import", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ImportStepStatesPreview(@PreviewParameter(ImportStepStates::class) state: ImportUiState) {
    PreviewScreen(state)
}

/** The FitNotes guide. */
@Preview(
    name = "Import - FitNotes guide, dark",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun ImportGuideFitNotesPreview() {
    PreviewScreen(ImportUiState(stage = ImportStage.Guide(HistoryImportSource.FITNOTES)))
}

@Preview(
    name = "Import - guide, twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun ImportGuideLargeFontPreview() {
    PreviewScreen(ImportUiState(stage = ImportStage.Guide(HistoryImportSource.HEVY)))
}

internal class ImportDialogStates :
    NamedStates<ImportUiState>(
        "a workout in progress" to ImportUiState(
            stage = ImportStage.Guide(HistoryImportSource.STRONG),
            pendingRequest = SAMPLE_REQUEST,
        ),
        "cancel while writing" to ImportUiState(
            stage = ImportStage.Running(
                HistoryImportSource.HEVY,
                HistoryImportProgress.Writing(workoutsWritten = 1_204, workoutsTotal = 3_120),
            ),
            confirmingCancel = true,
        ),
        "stop while storing photos" to ImportUiState(
            stage = ImportStage.Running(
                HistoryImportSource.HEVY,
                HistoryImportProgress.StoringPhotos(photosStored = 12, photosTotal = 40),
            ),
            confirmingCancel = true,
        ),
    )

@Preview(name = "Import", showBackground = true)
@Composable
fun ImportDialogStatesPreview(@PreviewParameter(ImportDialogStates::class) state: ImportUiState) {
    PreviewScreen(state)
}

@Preview(
    name = "Import - storing photos, dark",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun ImportStoringPhotosPreview() {
    PreviewScreen(
        ImportUiState(
            stage = ImportStage.Running(
                HistoryImportSource.HEVY,
                HistoryImportProgress.StoringPhotos(photosStored = 12, photosTotal = 40),
            ),
        ),
    )
}
