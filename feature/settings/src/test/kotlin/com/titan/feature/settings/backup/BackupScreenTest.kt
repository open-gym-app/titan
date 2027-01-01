package com.titan.feature.settings.backup

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.titan.core.domain.backup.AutoBackupSchedule
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.model.DataFootprint
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The backup screen, driven stateless with hand-built states. */
@RunWith(RobolectricTestRunner::class)
class BackupScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<BackupEvent>()
    private var pickerOpened = 0
    private val saved = mutableListOf<String>()
    private val shared = mutableListOf<String>()

    @Test
    fun `the footprint card shows the counts, the start date and the size`() {
        setContent(footprint = FOOTPRINT)

        composeTestRule.onNodeWithContentDescription("Sessions, 184").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Sets, 2,140").assertIsDisplayed()
        composeTestRule.onNodeWithText("Training since April 2024", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the export button reports the running build's version`() {
        setContent(appVersion = "1.4.2")

        composeTestRule.onNodeWithText("Export a backup").performScrollTo().performClick()

        assertEquals(listOf(BackupEvent.ExportRequested("1.4.2")), events)
    }

    @Test
    fun `an export in flight shows a determinate bar and holds both buttons inert`() {
        setContent(phase = BackupPhase.Exporting(rowsWritten = 26_000, rowsTotal = 52_000))

        composeTestRule.onNodeWithContentDescription("Exporting… 50%").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Export a backup").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Choose a backup file").assertIsNotEnabled()
    }

    @Test
    fun `a finished export names the file it wrote`() {
        setContent(lastExport = EXPORTED)

        composeTestRule
            .onNodeWithText("titan-backup-2026-09-06-1432.json", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a finished export offers to save a copy of the file it named`() {
        setContent(lastExport = EXPORTED)

        composeTestRule.onNodeWithText("Save a copy…").performScrollTo().performClick()

        assertEquals(listOf("titan-backup-2026-09-06-1432.json"), saved)
        assertEquals(emptyList<BackupEvent>(), events)
    }

    @Test
    fun `a finished export offers to share the file it named`() {
        setContent(lastExport = EXPORTED)

        composeTestRule.onNodeWithText("Share").performScrollTo().performClick()

        assertEquals(listOf("titan-backup-2026-09-06-1432.json"), shared)
        assertEquals(emptyList<BackupEvent>(), events)
    }

    @Test
    fun `an export that has not happened offers neither action`() {
        setContent(footprint = FOOTPRINT)

        assertTrue(
            "the copy and share actions belong to a finished export",
            composeTestRule.onAllNodesWithText("Save a copy…").fetchSemanticsNodes().isEmpty() &&
                composeTestRule.onAllNodesWithText("Share").fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun `a copy in flight says so and holds the card's own buttons inert`() {
        setContent(phase = BackupPhase.Saving, lastExport = EXPORTED)

        composeTestRule.onNodeWithContentDescription("Saving a copy…").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Save a copy…").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Share").assertIsNotEnabled()
    }

    @Test
    fun `a saved copy says where it went in the user's terms`() {
        setContent(lastExport = EXPORTED, lastSave = SaveOutcome.Succeeded)

        composeTestRule.onNodeWithText("saved where you chose", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a failed copy points at the destination rather than the backup`() {
        setContent(lastExport = EXPORTED, lastSave = SaveOutcome.Failed)

        composeTestRule.onNodeWithText("Choose another location", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("titan-backup-2026-09-06-1432.json", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a failed export says so and leaves the buttons usable`() {
        setContent(lastExport = ExportOutcome.Failed)

        composeTestRule.onNodeWithText(
            "Could not write the backup",
            substring = true,
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Export a backup").assertIsEnabled()
    }

    @Test
    fun `dismissing an outcome reports it`() {
        setContent(lastExport = ExportOutcome.Failed)

        composeTestRule.onNodeWithText("Dismiss").performScrollTo().performClick()

        assertEquals(listOf(BackupEvent.OutcomeDismissed), events)
    }

    @Test
    fun `the restore button opens the file picker and starts nothing`() {
        setContent(footprint = FOOTPRINT)

        composeTestRule.onNodeWithText("Choose a backup file").performScrollTo().performClick()

        assertEquals(1, pickerOpened)
        assertEquals(emptyList<BackupEvent>(), events)
    }

    @Test
    fun `the confirmation names the picked file`() {
        setContent(
            footprint = FOOTPRINT,
            pendingRestoreUri = SOME_URI,
            pendingRestoreName = "titan-backup-2026-09-06.json",
        )

        composeTestRule.onNodeWithText("File: titan-backup-2026-09-06.json").assertIsDisplayed()
    }

    @Test
    fun `a confirmation with no name yet leaves the line out`() {
        setContent(footprint = FOOTPRINT, pendingRestoreUri = SOME_URI)

        val lines = composeTestRule.onAllNodesWithText("File:", substring = true).fetchSemanticsNodes()
        assertTrue("no name, no line", lines.isEmpty())
    }

    @Test
    fun `the replace button is inert until the confirmation word is typed`() {
        setContent(footprint = FOOTPRINT, pendingRestoreUri = SOME_URI)

        composeTestRule.onNodeWithText("Replace").assertIsNotEnabled()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("RESTORE")

        composeTestRule.onNodeWithText("Replace").assertIsEnabled()
    }

    @Test
    fun `a wrong word leaves the replace button inert`() {
        setContent(footprint = FOOTPRINT, pendingRestoreUri = SOME_URI)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("DELETE")

        composeTestRule.onNodeWithText("Replace").assertIsNotEnabled()
        assertEquals(emptyList<BackupEvent>(), events)
    }

    @Test
    fun `the typed confirmation reports the restore`() {
        setContent(footprint = FOOTPRINT, pendingRestoreUri = SOME_URI)

        composeTestRule.onNode(hasSetTextAction()).performTextInput("restore")
        composeTestRule.onNodeWithText("Replace").performClick()

        assertEquals(listOf(BackupEvent.RestoreConfirmed), events)
    }

    @Test
    fun `cancelling the confirmation reports a dismissal and nothing else`() {
        setContent(footprint = FOOTPRINT, pendingRestoreUri = SOME_URI)

        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(listOf(BackupEvent.RestoreDismissed), events)
    }

    @Test
    fun `a restore in flight keeps the dialog up and inert`() {
        setContent(footprint = FOOTPRINT, phase = BackupPhase.Importing(rowsWritten = 100, rowsTotal = 52_000))

        composeTestRule.onNodeWithText("Restoring…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun `a finished restore says how much came back`() {
        setContent(lastRestore = RestoreOutcome.Succeeded(rowsRestored = 52_180))

        composeTestRule
            .onNodeWithText("Restored 52,180 rows", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a malformed file has its own message`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.MalformedJson("Unexpected EOF")))

        composeTestRule.onNodeWithText("Not a Titan backup", substring = true).performScrollTo().assertIsDisplayed()
        assertSaysNothingChanged()
    }

    @Test
    fun `an unsupported version names both versions`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.UnsupportedSchemaVersion(found = 2, supported = 1)))

        composeTestRule.onNodeWithText("version 2", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("version 1", substring = true).assertIsDisplayed()
        assertSaysNothingChanged()
    }

    @Test
    fun `a constraint violation has its own message`() {
        setContent(
            lastRestore = RestoreOutcome.Failed(ImportError.ConstraintViolation("workout_set.session_exercise_id 9")),
        )

        composeTestRule.onNodeWithText("is inconsistent", substring = true).performScrollTo().assertIsDisplayed()
        assertSaysNothingChanged()
    }

    @Test
    fun `a constraint violation found by SQLite says the open workout may have closed`() {
        setContent(
            lastRestore = RestoreOutcome.Failed(
                ImportError.ConstraintViolation("UNIQUE constraint failed: tag.name", liveStateCleared = true),
            ),
        )

        composeTestRule.onNodeWithText("is inconsistent", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("may have been closed", substring = true).assertIsDisplayed()
        assertPromisesNothing()
    }

    @Test
    fun `an IO failure has its own message`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.IoFailure("permission denied")))

        composeTestRule.onNodeWithText("could not be read", substring = true).performScrollTo().assertIsDisplayed()
        assertSaysNothingChanged()
    }

    @Test
    fun `an IO failure inside the transaction says the open workout may have closed`() {
        setContent(
            lastRestore = RestoreOutcome.Failed(ImportError.IoFailure("disk full", liveStateCleared = true)),
        )

        composeTestRule.onNodeWithText("could not be written", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("may have been closed", substring = true).assertIsDisplayed()
        assertPromisesNothing()
    }

    @Test
    fun `a file too large to be a backup names the limit`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.DocumentTooLarge(limitBytes = 64L * 1024 * 1024)))

        composeTestRule.onNodeWithText(
            "more than Titan can restore",
            substring = true,
        ).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("MB", substring = true).assertIsDisplayed()
        assertSaysNothingChanged()
    }

    @Test
    fun `live state that could not be cleared says what may have closed`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.LiveStateNotCleared("draft file is read-only")))

        composeTestRule.onNodeWithText("Not restored", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("may have been closed", substring = true).assertIsDisplayed()
        assertPromisesNothing()
    }

    @Test
    fun `settings that did not land say the rows did, and promise nothing else`() {
        setContent(
            lastRestore = RestoreOutcome.Failed(
                ImportError.SettingsNotRestored(rowsRestored = 52_180, reason = "read-only filesystem"),
            ),
        )

        composeTestRule.onNodeWithText("Restored 52,180 rows", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("settings could not be saved", substring = true).assertIsDisplayed()
        assertPromisesNothing()
    }

    @Test
    fun `reminders that could not be rescheduled say the settings were restored`() {
        setContent(
            lastRestore = RestoreOutcome.Failed(
                ImportError.RemindersNotRescheduled(rowsRestored = 52_180, reason = "alarm manager unavailable"),
            ),
        )

        composeTestRule.onNodeWithText("Restored 52,180 rows and your settings", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("reminder could not be updated", substring = true).assertIsDisplayed()
        assertPromisesNothing()
    }

    @Test
    fun `a failed restore leaves both actions available`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.MalformedJson("bad")))

        composeTestRule.onNodeWithText("Export a backup").performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithText("Choose a backup file").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `the technical reason is not shown to the user`() {
        setContent(lastRestore = RestoreOutcome.Failed(ImportError.MalformedJson("Unexpected EOF at offset 4211")))

        val leaked = composeTestRule.onAllNodesWithText("4211", substring = true).fetchSemanticsNodes()
        assertTrue("the parser's own message should stay in the log", leaked.isEmpty())
    }

    @Test
    fun `the auto-backup row is off and says nothing is scheduled`() {
        setContent()

        composeTestRule.onNodeWithText("Weekly auto-backup").performScrollTo().assertIsOff()
        composeTestRule.onNodeWithText("Off. Nothing is written on a schedule.").assertIsDisplayed()
    }

    @Test
    fun `tapping the row asks for it to be turned on`() {
        setContent()

        composeTestRule.onNodeWithText("Weekly auto-backup").performScrollTo().performClick()

        assertEquals(listOf(BackupEvent.AutoBackupToggled(true)), events)
    }

    @Test
    fun `tapping a row that is on asks for it to be turned off`() {
        setContent(autoBackup = AutoBackupSchedule(enabled = true))

        composeTestRule.onNodeWithText("Weekly auto-backup").performScrollTo().performClick()

        assertEquals(listOf(BackupEvent.AutoBackupToggled(false)), events)
    }

    @Test
    fun `a schedule that has run names the day it last did`() {
        setContent(autoBackup = AutoBackupSchedule(enabled = true, lastSuccessAt = LAST_BACKUP_AT))

        composeTestRule.onNodeWithText("Weekly auto-backup").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("Last backup Apr 26").assertIsDisplayed()
    }

    @Test
    fun `a schedule that has never run says when the first one will be`() {
        setContent(autoBackup = AutoBackupSchedule(enabled = true))

        composeTestRule.onNodeWithText("On. The first one runs", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a run that gave up is reported beside the last good backup`() {
        setContent(
            autoBackup = AutoBackupSchedule(
                enabled = true,
                lastSuccessAt = LAST_BACKUP_AT,
                lastFailureAt = LAST_FAILURE_AT,
            ),
        )

        composeTestRule.onNodeWithText("The last automatic backup failed", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Last backup Apr 26").assertIsDisplayed()
    }

    @Test
    fun `an automatic backup too large to restore is reported beside its date`() {
        setContent(
            autoBackup = AutoBackupSchedule(enabled = true, lastSuccessAt = LAST_BACKUP_AT, isLastRestorable = false),
        )

        composeTestRule.onNodeWithText("The last automatic backup is over", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Last backup Apr 26").assertIsDisplayed()
    }

    @Test
    fun `an export warns only when it is too large to restore`() {
        var outcome by mutableStateOf(EXPORTED)
        composeTestRule.setContent {
            TitanTheme {
                BackupScreen(
                    appVersion = "1.0",
                    state = BackupUiState(lastExport = outcome),
                    onEvent = {},
                    onBack = {},
                    onPickFile = {},
                    onSaveCopy = {},
                    onShare = {},
                )
            }
        }
        composeTestRule.onNodeWithText("more than Titan can restore", substring = true).assertDoesNotExist()

        outcome = EXPORTED.copy(isRestorable = false)

        composeTestRule.onNodeWithText("more than Titan can restore", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a failure is not reported once the schedule is off`() {
        setContent(autoBackup = AutoBackupSchedule(enabled = false, lastFailureAt = LAST_FAILURE_AT))

        val reported = composeTestRule
            .onAllNodesWithText("The last automatic backup failed", substring = true)
            .fetchSemanticsNodes()
        assertTrue("a schedule that is off should not report on runs it will not make", reported.isEmpty())
    }

    @Test
    fun `a backup too large to restore is not reported once the schedule is off`() {
        setContent(
            autoBackup = AutoBackupSchedule(enabled = false, lastSuccessAt = LAST_BACKUP_AT, isLastRestorable = false),
        )

        composeTestRule.onNodeWithText("The last automatic backup is over", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the screen says automatic backups go with the app and with delete all data`() {
        setContent()

        composeTestRule.onNodeWithText("until you uninstall the app or delete all data", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the screen says turning automatic backup off keeps the files`() {
        setContent(autoBackup = AutoBackupSchedule(enabled = false, lastSuccessAt = 1_777_161_600_000L))

        composeTestRule.onNodeWithText("even after you turn this off", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a toggle that could not be stored explains itself`() {
        setContent(autoBackupSaveFailed = true)

        composeTestRule.onNodeWithText("That switch could not be saved", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun assertSaysNothingChanged() {
        composeTestRule.onNodeWithText("Nothing was changed", substring = true).assertIsDisplayed()
    }

    /** For the failures that left something changed: none of them may claim the device is untouched. */
    private fun assertPromisesNothing() {
        val promises = composeTestRule
            .onAllNodesWithText("Nothing was changed", substring = true)
            .fetchSemanticsNodes()
        assertTrue("this failure must not claim the device is untouched", promises.isEmpty())
    }

    private fun setContent(
        footprint: DataFootprint = DataFootprint(),
        phase: BackupPhase = BackupPhase.Idle,
        pendingRestoreUri: String? = null,
        pendingRestoreName: String? = null,
        lastExport: ExportOutcome? = null,
        lastRestore: RestoreOutcome? = null,
        lastSave: SaveOutcome? = null,
        autoBackup: AutoBackupSchedule = AutoBackupSchedule(),
        autoBackupSaveFailed: Boolean = false,
        appVersion: String = "1.0",
    ) {
        composeTestRule.setContent {
            TitanTheme {
                BackupScreen(
                    state = BackupUiState(
                        footprint = footprint,
                        phase = phase,
                        pendingRestoreUri = pendingRestoreUri,
                        pendingRestoreName = pendingRestoreName,
                        lastExport = lastExport,
                        lastRestore = lastRestore,
                        lastSave = lastSave,
                        autoBackup = autoBackup,
                        autoBackupSaveFailed = autoBackupSaveFailed,
                    ),
                    appVersion = appVersion,
                    onEvent = events::add,
                    onBack = {},
                    onPickFile = { pickerOpened++ },
                    onSaveCopy = saved::add,
                    onShare = shared::add,
                )
            }
        }
    }

    private companion object {

        /** April 2024. */
        const val FIRST_SESSION_AT = 1_711_929_600_000L

        const val SOME_URI = "content://downloads/titan-backup.json"

        /** 2026-04-26. */
        const val LAST_BACKUP_AT = 1_777_161_600_000L

        /** A week after it. */
        const val LAST_FAILURE_AT = 1_777_766_400_000L

        /** A finished export. */
        val EXPORTED = ExportOutcome.Succeeded(
            fileName = "titan-backup-2026-09-06-1432.json",
            rowsWritten = 52_180,
        )

        val FOOTPRINT = DataFootprint(
            sessions = 184,
            sets = 2_140,
            templates = 6,
            personalRecords = 23,
            customExercises = 2,
            bodyMeasurements = 61,
            firstSessionAt = FIRST_SESSION_AT,
            databaseBytes = 2_411_724,
        )
    }
}
