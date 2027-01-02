package com.titan.feature.settings

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.component.BarWeightDialog
import com.titan.feature.settings.component.TrainingGoalDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

/** The settings screen, driven stateless with hand-built states. */
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<SettingsEvent>()
    private val openedLinks = mutableListOf<String>()
    private var notificationSettingsOpened = 0
    private var remindersOpened = 0

    /** How many times the Backup & restore row asked to navigate. */
    private var backupOpened = 0
    private var importOpened = 0

    /** How many times the Open source licences row asked to navigate. */
    private var licencesOpened = 0

    /** How many times the Health Connect row asked to navigate. */
    private var healthConnectOpened = 0

    @Test
    fun `every enabled row shows the value that is stored`() {
        setContent(
            UserPreferences(
                theme = ThemePreference.DARK,
                unitSystem = UnitSystem.METRIC,
                defaultRestDuration = 150.seconds,
                barWeight = 15_000_000,
                trainingGoal = TrainingGoal.ENDURANCE,
                fitnessLevel = FitnessLevel.INTERMEDIATE,
                oneRepMaxFormula = OneRepMaxFormula.BRZYCKI,
            ),
        )

        listOf("Dark", "Metric", "2:30", "15 kg", "Endurance", "Intermediate", "Brzycki").forEach { value ->
            composeTestRule.onNode(hasStateDescription(value)).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `the bar weight is shown in the stored unit system`() {
        setContent(UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_411_657))

        composeTestRule.onNode(hasStateDescription("45 lb")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `the font scale row is information, not a control`() {
        setContent()

        composeTestRule.onNodeWithText("Font scale").performScrollTo().assert(hasClickAction().not())
        composeTestRule.onNodeWithText("System").assertIsDisplayed()
        composeTestRule.onNodeWithText("Follows your device text size").assertIsDisplayed()
    }

    @Test
    fun `the version row shows the running build`() {
        setContent(appVersion = "1.4.2")

        composeTestRule.onNodeWithText("1.4.2").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `tapping a settings row asks for its picker`() {
        setContent(UserPreferences(theme = ThemePreference.SYSTEM))

        composeTestRule.onNodeWithText("Theme").performClick()

        assertEquals(listOf(SettingsEvent.DialogRequested(SettingsDialog.THEME)), events)
    }

    @Test
    fun `the theme picker reports the scheme that was chosen`() {
        setContent(UserPreferences(theme = ThemePreference.SYSTEM), dialog = SettingsDialog.THEME)

        composeTestRule.onNodeWithText("Dark").performClick()

        assertTrue(SettingsEvent.ThemeSelected(ThemePreference.DARK) in events)
    }

    @Test
    fun `the units row reports the system that was chosen`() {
        setContent(dialog = SettingsDialog.UNITS)

        composeTestRule.onNodeWithText("Imperial").performClick()

        assertTrue(SettingsEvent.UnitSystemSelected(UnitSystem.IMPERIAL) in events)
    }

    @Test
    fun `the rest timer picker reports a duration`() {
        setContent(dialog = SettingsDialog.REST_DURATION)

        composeTestRule.onNodeWithText("3:00").performScrollTo().performClick()

        assertTrue(SettingsEvent.RestDurationSelected(180.seconds) in events)
    }

    @Test
    fun `the training goal picker reports a goal on Save`() {
        setContent(dialog = SettingsDialog.TRAINING_GOAL)

        composeTestRule.onNodeWithText("Hypertrophy").performClick()
        assertTrue(events.isEmpty())
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.TrainingGoalSelected(TrainingGoal.HYPERTROPHY)), events)
    }

    @Test
    fun `choosing CUSTOM asks for the range and the step, and reports them in milligrams`() {
        setContent(
            UserPreferences(customRepRange = RepRange(8, 12), customIncrement = 2_500_000),
            dialog = SettingsDialog.TRAINING_GOAL,
        )

        composeTestRule.onNodeWithText("Reps from").assertDoesNotExist()

        composeTestRule.onNodeWithText("Custom").performClick()
        composeTestRule.onNodeWithText("Reps from").performTextReplacement("6")
        composeTestRule.onNodeWithText("Reps to").performTextReplacement("10")
        composeTestRule.onNodeWithText("Weight step (kg)").performTextReplacement("1.25")
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(
            listOf(
                SettingsEvent.TrainingGoalSelected(
                    TrainingGoal.CUSTOM,
                    customRepRange = RepRange(6, 10),
                    customIncrement = 1_250_000,
                ),
            ),
            events,
        )
    }

    @Test
    fun `a CUSTOM range the wrong way round cannot be saved, and says why`() {
        setContent(UserPreferences(trainingGoal = TrainingGoal.CUSTOM), dialog = SettingsDialog.TRAINING_GOAL)

        composeTestRule.onNodeWithText("Reps from").performTextReplacement("12")
        composeTestRule.onNodeWithText("Reps to").performTextReplacement("8")

        composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Enter a range from 1 to 100 reps, lowest first")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the CUSTOM step field is seeded with the rack's own step when none is stored`() {
        setContent(UserPreferences(trainingGoal = TrainingGoal.CUSTOM), dialog = SettingsDialog.TRAINING_GOAL)

        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(
            listOf(
                SettingsEvent.TrainingGoalSelected(
                    TrainingGoal.CUSTOM,
                    customRepRange = RepRange.DEFAULT_CUSTOM,
                    customIncrement = 2_500_000,
                ),
            ),
            events,
        )
    }

    @Test
    fun `the fitness level picker reports a level`() {
        setContent(dialog = SettingsDialog.FITNESS_LEVEL)

        composeTestRule.onNodeWithText("Advanced").performClick()

        assertTrue(SettingsEvent.FitnessLevelSelected(FitnessLevel.ADVANCED) in events)
    }

    @Test
    fun `the one-rep-max formula picker reports the formula that was chosen`() {
        setContent(dialog = SettingsDialog.ONE_REP_MAX_FORMULA)

        composeTestRule.onNodeWithText("Brzycki").performClick()

        assertTrue(SettingsEvent.OneRepMaxFormulaSelected(OneRepMaxFormula.BRZYCKI) in events)
    }

    @Test
    fun `the bar weight dialog reports milligrams, converted from what was typed`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.METRIC, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNodeWithText("15 kg").performClick()
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(15_000_000)), events)
    }

    @Test
    fun `an imperial bar weight is converted on the way in`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNodeWithText("45 lb").performClick()
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(20_411_657)), events)
    }

    @Test
    fun `saving the bar weight dialog untouched in pounds leaves the bar as it was`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(20_000_000)), events)
    }

    @Test
    fun `a preset replaces a bar weight that only rounds to it`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.METRIC, barWeight = 19_998_888),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNodeWithText("20 kg").performClick()
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(20_000_000)), events)
    }

    @Test
    fun `typing after a preset replaces it`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.METRIC, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNodeWithText("15 kg").performClick()
        composeTestRule.onNode(hasSetTextAction()).performTextReplacement("12")
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(12_000_000)), events)
    }

    @Test
    fun `the limit the bar weight dialog names in pounds can be saved`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )
        val field = composeTestRule.onNode(hasSetTextAction())

        field.performTextReplacement("22046.23")
        composeTestRule.onNodeWithText("22046.22 lb", substring = true).assertIsDisplayed()
        field.performTextReplacement("22046.22")
        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(listOf(SettingsEvent.BarWeightSelected(9_999_997_179)), events)
    }

    @Test
    fun `saving the training goal dialog untouched in pounds leaves the custom step as it was`() {
        setContent(
            UserPreferences(
                unitSystem = UnitSystem.IMPERIAL,
                trainingGoal = TrainingGoal.CUSTOM,
                customIncrement = 2_500_000,
            ),
            dialog = SettingsDialog.TRAINING_GOAL,
        )

        composeTestRule.onNodeWithText("Save").performClick()

        assertEquals(
            listOf(
                SettingsEvent.TrainingGoalSelected(
                    TrainingGoal.CUSTOM,
                    customRepRange = RepRange.DEFAULT_CUSTOM,
                    customIncrement = 2_500_000,
                ),
            ),
            events,
        )
    }

    @Test
    fun `an untouched bar weight survives a language change while the dialog is open`() {
        val confirmed = mutableListOf<Long>()
        val restoration = StateRestorationTester(composeTestRule)

        withLocale(Locale.FRANCE) {
            restoration.setContent {
                TitanTheme {
                    BarWeightDialog(20_000_000, UnitSystem.IMPERIAL, onConfirm = { confirmed += it }, onDismiss = {})
                }
            }
            composeTestRule.onNodeWithText("44,09").assertIsDisplayed()

            Locale.setDefault(Locale.US)
            restoration.emulateSavedInstanceStateRestore()
            composeTestRule.onNodeWithText("Save").performClick()
        }

        assertEquals(listOf(20_000_000L), confirmed)
    }

    @Test
    fun `an untouched custom step survives a language change while the dialog is open`() {
        val confirmed = mutableListOf<Long?>()
        val restoration = StateRestorationTester(composeTestRule)

        withLocale(Locale.FRANCE) {
            restoration.setContent {
                TitanTheme {
                    TrainingGoalDialog(
                        goal = TrainingGoal.CUSTOM,
                        customRepRange = RepRange.DEFAULT_CUSTOM,
                        customIncrement = 2_500_000,
                        unitSystem = UnitSystem.IMPERIAL,
                        onConfirm = { _, _, step -> confirmed += step },
                        onDismiss = {},
                    )
                }
            }
            composeTestRule.onNodeWithText("5,51").assertExists()

            Locale.setDefault(Locale.US)
            restoration.emulateSavedInstanceStateRestore()
            composeTestRule.onNodeWithText("Save").performClick()
        }

        assertEquals(listOf<Long?>(2_500_000), confirmed)
    }

    @Test
    fun `the dialog opens usable in a locale whose digits are not ASCII`() {
        withLocale(Locale.forLanguageTag("fa")) {
            setContent(
                UserPreferences(unitSystem = UnitSystem.METRIC, barWeight = 20_000_000),
                dialog = SettingsDialog.BAR_WEIGHT,
            )

            composeTestRule.onNodeWithText("Enter a weight above zero", substring = true).assertDoesNotExist()
            composeTestRule.onNodeWithText("Save").assertIsEnabled().performClick()

            assertEquals(listOf(SettingsEvent.BarWeightSelected(20_000_000)), events)
        }
    }

    @Test
    fun `a weight that rounds away to nothing cannot be saved`() {
        setContent(
            UserPreferences(unitSystem = UnitSystem.METRIC, barWeight = 20_000_000),
            dialog = SettingsDialog.BAR_WEIGHT,
        )

        composeTestRule.onNode(hasSetTextAction()).performTextClearance()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("0.0000001")

        composeTestRule.onNodeWithText("Save").assertIsNotEnabled()
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `a row for an unshipped feature is announced as disabled, not merely greyed`() {
        setContent()

        listOf(
            "Marketplace deals",
            "Donate",
        ).forEach { label ->
            composeTestRule.onNodeWithText(label).performScrollTo().assertIsNotEnabled()
        }
    }

    @Test
    fun `tapping a disabled row does nothing at all`() {
        setContent()

        composeTestRule.onNodeWithText("Donate").performScrollTo().performClick()

        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the Health Connect row is hidden where Health Connect is not offered`() {
        setContent(healthConnectOffered = false)

        composeTestRule.onNodeWithText("Health Connect").assertDoesNotExist()
    }

    @Test
    fun `the Health Connect row navigates rather than reporting an event`() {
        setContent(healthConnectOffered = true)

        composeTestRule.onNodeWithText("Health Connect").performScrollTo().assertIsEnabled().performClick()

        assertEquals(1, healthConnectOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the backup row navigates rather than reporting an event`() {
        setContent()

        composeTestRule.onNodeWithText("Backup & restore").performScrollTo().performClick()

        assertEquals(1, backupOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the import row navigates, and says it adds rather than replaces`() {
        setContent()

        composeTestRule.onNodeWithText("nothing is replaced", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Import from another app").performScrollTo().performClick()

        assertEquals(1, importOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `every notification kind gets a switch that reads the stored value`() {
        setContent(
            UserPreferences(
                notifications = NotificationPreferences(
                    enabled = setOf(NotificationKind.REST_TIMER, NotificationKind.PROGRESSION),
                ),
            ),
        )

        composeTestRule.onNodeWithText("Rest timer alerts").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("Streaks and rewards").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("Unfinished sessions").performScrollTo().assertIsOff()
    }

    @Test
    fun `the warm-up switch reads the stored setting and reports a flip`() {
        setContent(UserPreferences(warmupSuggestions = true))

        composeTestRule.onNodeWithText("Warm-up suggestions").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("Warm-up suggestions").performClick()

        assertEquals(listOf(SettingsEvent.WarmupSuggestionsToggled(false)), events)
    }

    @Test
    fun `the rest timer switch reads the stored setting and reports a flip`() {
        setContent(UserPreferences(autoOpenRestTimer = true))

        composeTestRule.onNodeWithText("Show rest timer after a set").performScrollTo().assertIsOn()
        composeTestRule.onNodeWithText("Show rest timer after a set").performClick()

        assertEquals(listOf(SettingsEvent.AutoOpenRestTimerToggled(false)), events)
    }

    @Test
    fun `the warm-up switch reads as off when it is`() {
        setContent(UserPreferences(warmupSuggestions = false))

        composeTestRule.onNodeWithText("Warm-up suggestions").performScrollTo().assertIsOff()
    }

    @Test
    fun `flipping a switch reports the kind and the direction`() {
        setContent(UserPreferences(notifications = NotificationPreferences(enabled = emptySet())))

        composeTestRule.onNodeWithText("Unfinished sessions").performScrollTo().performClick()

        assertEquals(
            listOf(SettingsEvent.Notification.Toggled(NotificationKind.SESSION, true)),
            events,
        )
    }

    @Test
    fun `the reminders row reads back the schedule rather than carrying a switch`() =
        withLocale(Locale.UK) {
            setContent(
                UserPreferences(
                    notifications = NotificationPreferences(enabled = setOf(NotificationKind.REMINDERS)),
                    reminders = ReminderPreferences(
                        days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                        timeOfDay = LocalTime.of(18, 0),
                    ),
                ),
            )

            composeTestRule.onNode(hasStateDescription("MWF · 18:00")).performScrollTo().assertIsDisplayed()
        }

    @Test
    fun `a reminder that is switched off reads as off, whatever is scheduled`() =
        withLocale(Locale.UK) {
            setContent(
                UserPreferences(
                    notifications = NotificationPreferences(enabled = emptySet()),
                    reminders = ReminderPreferences(timeOfDay = LocalTime.of(18, 0)),
                ),
            )

            composeTestRule.onNode(hasStateDescription("Off")).performScrollTo().assertIsDisplayed()
            composeTestRule.onNode(hasStateDescription("MWF · 18:00")).assertDoesNotExist()
        }

    @Test
    fun `the reminders row opens the reminder screen instead of toggling anything`() {
        setContent()

        composeTestRule.onNodeWithText("Workout reminders").performScrollTo().performClick()

        assertEquals(1, remindersOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the whole row is the switch, not just the switch`() {
        setContent(
            UserPreferences(notifications = NotificationPreferences(enabled = setOf(NotificationKind.REST_TIMER))),
        )

        composeTestRule.onNodeWithText("Rest timer alerts").performScrollTo().performClick()

        assertEquals(
            listOf(SettingsEvent.Notification.Toggled(NotificationKind.REST_TIMER, false)),
            events,
        )
    }

    @Test
    fun `a blocked permission is said out loud, and only over the switches it affects`() {
        setContent(
            UserPreferences(notifications = NotificationPreferences(enabled = setOf(NotificationKind.REST_TIMER))),
            notificationPermission = NotificationPermissionState.DENIED,
        )

        composeTestRule.onNodeWithText("Notifications are blocked").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("BLOCKED").assertCountEquals(1)
    }

    @Test
    fun `the blocked row leads into the system settings`() {
        setContent(notificationPermission = NotificationPermissionState.DENIED)

        composeTestRule.onNodeWithText("Notifications are blocked").performScrollTo().performClick()

        assertEquals(1, notificationSettingsOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `a permission nobody has asked for offers to ask`() {
        setContent(notificationPermission = NotificationPermissionState.NOT_REQUESTED)

        composeTestRule.onNodeWithText("Notifications are blocked").assertDoesNotExist()
        composeTestRule.onNodeWithText("Allow notifications").performScrollTo().performClick()

        assertEquals(listOf(SettingsEvent.Notification.PermissionRequested), events)
    }

    @Test
    fun `a granted permission says nothing at all`() {
        setContent(notificationPermission = NotificationPermissionState.GRANTED)

        composeTestRule.onNodeWithText("Notifications are blocked").assertDoesNotExist()
        composeTestRule.onNodeWithText("Allow notifications").assertDoesNotExist()
        composeTestRule.onAllNodesWithText("BLOCKED").assertCountEquals(0)
    }

    @Test
    fun `the restore row counts what is missing and asks for its dialog`() {
        setContent(missingDefaultTemplates = listOf("Legs", "Push", "HIIT"))

        composeTestRule.onNodeWithText("3 deleted defaults can be added back").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Restore default templates").assertIsEnabled().performClick()

        assertEquals(listOf(SettingsEvent.DialogRequested(SettingsDialog.RESTORE_TEMPLATES)), events)
    }

    @Test
    fun `with nothing missing the restore row is disabled and says why`() {
        setContent(missingDefaultTemplates = emptyList())

        composeTestRule.onNodeWithText("Every default template is in your list").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Restore default templates").assertIsNotEnabled().performClick()

        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the restore dialog names the count and the templates it adds`() {
        setContent(dialog = SettingsDialog.RESTORE_TEMPLATES, missingDefaultTemplates = listOf("Legs", "Push", "HIIT"))

        composeTestRule.onNodeWithText("Adds 3 templates you deleted: Legs, Push, HIIT").assertIsDisplayed()
        composeTestRule.onNodeWithText("Restore").performClick()
        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(
            listOf(SettingsEvent.RestoreDefaultTemplatesConfirmed, SettingsEvent.DialogDismissed),
            events,
        )
    }

    @Test
    fun `the restore dialog agrees with a single template`() {
        setContent(dialog = SettingsDialog.RESTORE_TEMPLATES, missingDefaultTemplates = listOf("Legs"))

        composeTestRule.onNodeWithText("Adds 1 template you deleted: Legs").assertIsDisplayed()
    }

    @Test
    fun `a finished restore is reported with its count`() {
        setContent(message = SettingsMessage.TemplatesRestored(3))

        composeTestRule.waitUntil {
            composeTestRule.onAllNodesWithText("3 templates restored").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(SettingsEvent.MessageShown in events)
    }

    @Test
    fun `a restore that found nothing to add says so rather than counting zero`() {
        setContent(message = SettingsMessage.TemplatesRestored(0))

        composeTestRule.waitUntil {
            composeTestRule.onAllNodesWithText("Nothing to restore: every default template is already there")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun `the delete row opens the confirmation`() {
        setContent()

        composeTestRule.onNodeWithText("Delete all data").performScrollTo().performClick()

        assertEquals(listOf(SettingsEvent.DialogRequested(SettingsDialog.DELETE_ALL)), events)
    }

    @Test
    fun `the confirmation says exactly what is lost`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        listOf("184", "sessions", "2,140", "sets", "every setting, back to its defaults")
            .forEach { line ->
                composeTestRule.onNodeWithText(line).performScrollTo().assertIsDisplayed()
            }
    }

    @Test
    fun `the confirmation says the backups on this phone go too`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        composeTestRule.onNodeWithText("Titan’s automatic backups", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Copies saved elsewhere stay", substring = true).assertIsDisplayed()
    }

    @Test
    fun `the confirmation with nothing logged still says the backups go`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = DataFootprint())

        composeTestRule.onNodeWithText("Titan’s automatic backups", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `a kind the user has none of is not listed`() {
        setContent(
            dialog = SettingsDialog.DELETE_ALL,
            footprint = DataFootprint(sessions = 3, sets = 12),
        )

        composeTestRule.onNodeWithText("templates").assertDoesNotExist()
        composeTestRule.onNodeWithText("personal records").assertDoesNotExist()
    }

    @Test
    fun `the destructive button is inert until the word is typed`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        composeTestRule.onNodeWithText("Delete everything").assertIsNotEnabled()

        composeTestRule.onNodeWithText("Type DELETE to confirm").performScrollTo().assertIsDisplayed()
        typeConfirmation("DELET")
        composeTestRule.onNodeWithText("Delete everything").assertIsNotEnabled()
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `typing the word arms the button, and pressing it reports the deletion`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        typeConfirmation("DELETE")

        composeTestRule.onNodeWithText("Delete everything").assertIsEnabled().performClick()

        assertEquals(listOf(SettingsEvent.DeleteAllConfirmed), events)
    }

    @Test
    fun `the word is accepted whatever case it is typed in`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        typeConfirmation("delete")

        composeTestRule.onNodeWithText("Delete everything").assertIsEnabled()
    }

    @Test
    fun `cancelling reports a dismissal and never a deletion`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT)

        typeConfirmation("DELETE")
        composeTestRule.onNodeWithText("Cancel").performClick()

        assertEquals(listOf(SettingsEvent.DialogDismissed), events)
    }

    @Test
    fun `a running wipe locks the dialog rather than letting it be started twice`() {
        setContent(dialog = SettingsDialog.DELETE_ALL, footprint = FOOTPRINT, isDeleting = true)

        composeTestRule.onNodeWithText("Deleting…").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun `the GitHub row opens the repository`() {
        setContent()

        composeTestRule.onNodeWithText("Open source · GitHub").performScrollTo().performClick()

        assertEquals(listOf("https://github.com/open-gym-app/titan"), openedLinks)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    @Test
    fun `the open source licences row opens the licences screen`() {
        setContent()

        composeTestRule.onNodeWithText("Open source licences").performScrollTo().performClick()

        assertEquals(1, licencesOpened)
        assertEquals(emptyList<SettingsEvent>(), events)
    }

    /** Runs [block] with [locale] as the default, and puts the previous one back. */
    private fun withLocale(
        locale: Locale,
        block: () -> Unit,
    ) {
        val previous = Locale.getDefault()
        Locale.setDefault(locale)
        try {
            block()
        } finally {
            Locale.setDefault(previous)
        }
    }

    /** The dialog has exactly one field, and it is the confirmation. */
    private fun typeConfirmation(text: String) {
        composeTestRule.onNode(hasSetTextAction()).performTextInput(text)
    }

    private fun setContent(
        preferences: UserPreferences = UserPreferences(),
        dialog: SettingsDialog? = null,
        footprint: DataFootprint = DataFootprint(),
        isDeleting: Boolean = false,
        appVersion: String = "1.0",
        notificationPermission: NotificationPermissionState = NotificationPermissionState.GRANTED,
        missingDefaultTemplates: List<String> = emptyList(),
        message: SettingsMessage? = null,
        healthConnectOffered: Boolean = false,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                SettingsScreen(
                    state = SettingsUiState(
                        preferences = preferences,
                        footprint = footprint,
                        dialog = dialog,
                        isDeleting = isDeleting,
                        notificationPermission = notificationPermission,
                        missingDefaultTemplates = missingDefaultTemplates,
                        message = message,
                        healthConnectOffered = healthConnectOffered,
                    ),
                    appVersion = appVersion,
                    onEvent = events::add,
                    onBack = {},
                    onOpenBackup = { backupOpened++ },
                    onOpenImport = { importOpened++ },
                    onOpenLink = openedLinks::add,
                    onOpenNotificationSettings = { notificationSettingsOpened++ },
                    onOpenReminders = { remindersOpened++ },
                    onOpenLicences = { licencesOpened++ },
                    onOpenHealthConnect = { healthConnectOpened++ },
                )
            }
        }
    }

    private companion object {
        val FOOTPRINT = DataFootprint(
            sessions = 184,
            sets = 2_140,
            templates = 6,
            personalRecords = 23,
            customExercises = 2,
            bodyMeasurements = 61,
        )
    }
}
