package com.titan.feature.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.ui.component.WeekDay
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What Home draws, and what it reports, driven by hand-built state. */
@RunWith(RobolectricTestRunner::class)
class HomeScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<HomeEvent>()
    private val resumed = mutableListOf<Long>()
    private val startedFromTemplate = mutableListOf<Long>()
    private var startedEmpty = 0
    private var openedTemplates = 0
    private var openedSessions = 0
    private var openedRecords = 0
    private var openedStats = 0
    private var openedQuestLog = 0

    @Test
    fun `an open workout is drawn with its clock and where it was left`() {
        setContent(state(resume = RUNNING))

        composeTestRule.onNodeWithText("Push Day · Upper").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bench press · set 3").assertIsDisplayed()
    }

    @Test
    fun `the banner is one sentence, not a clock on its own`() {
        setContent(state(resume = RUNNING))

        composeTestRule
            .onNodeWithContentDescription("Running · 23:14, Push Day · Upper, Bench press · set 3")
            .assertIsDisplayed()
    }

    @Test
    fun `a paused workout says so rather than looking like a stopped clock`() {
        setContent(state(resume = RUNNING.copy(isPaused = true)))

        composeTestRule
            .onNodeWithContentDescription("Paused · 23:14, Push Day · Upper, Bench press · set 3")
            .assertIsDisplayed()
    }

    @Test
    fun `resuming reports the session to open`() {
        setContent(state(resume = RUNNING))

        composeTestRule.onNodeWithText("RESUME").performClick()

        assertEquals(listOf(7L), resumed)
    }

    @Test
    fun `the whole banner resumes, not only the button on it`() {
        setContent(state(resume = RUNNING))

        composeTestRule.onNodeWithText("Push Day · Upper").performClick()

        assertEquals(listOf(7L), resumed)
    }

    @Test
    fun `nothing running draws no banner`() {
        setContent(state(resume = null))

        composeTestRule.onNodeWithText("Push Day · Upper").assertDoesNotExist()
        composeTestRule.onNodeWithText("RESUME").assertDoesNotExist()
    }

    @Test
    fun `discard asks rather than deletes`() {
        setContent(state(resume = RUNNING))

        composeTestRule.onNodeWithText("Discard").performClick()

        assertEquals(listOf(HomeEvent.DiscardRequested), events)
    }

    @Test
    fun `the confirmation says what the workout costs`() {
        setContent(state(resume = RUNNING).copy(confirmingDiscard = true))

        composeTestRule.onNodeWithText("Discard this workout?").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("11 logged sets will be deleted. This cannot be undone.")
            .assertIsDisplayed()
    }

    @Test
    fun `confirming the discard reports it`() {
        setContent(state(resume = RUNNING).copy(confirmingDiscard = true))

        composeTestRule.onNode(hasAnyAncestor(isDialog()) and hasText("Discard")).performClick()

        assertEquals(listOf(HomeEvent.DiscardConfirmed), events)
    }

    @Test
    fun `keeping the workout dismisses the question`() {
        setContent(state(resume = RUNNING).copy(confirmingDiscard = true))

        composeTestRule.onNodeWithText("Keep training").performClick()

        assertEquals(listOf(HomeEvent.DiscardDismissed), events)
    }

    @Test
    fun `a discard in flight cannot be asked for twice`() {
        setContent(state(resume = RUNNING).copy(confirmingDiscard = true, isDiscarding = true))

        composeTestRule
            .onNode(hasAnyAncestor(isDialog()) and hasText("Discard"))
            .assertIsNotEnabled()
    }

    @Test
    fun `the empty-session action reports it`() {
        setContent(state())

        composeTestRule.onNodeWithText("START EMPTY SESSION").performClick()

        assertEquals(1, startedEmpty)
    }

    @Test
    fun `the saved templates are listed under a heading that says whose they are`() {
        setContent(state())

        composeTestRule.onNodeWithText("YOUR TEMPLATES").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Push Day, 8 ex · ~55m, Strength")
            .assertExists()
        composeTestRule.onNodeWithText("Start from template").assertDoesNotExist()
    }

    @Test
    fun `the list's last row opens every template`() {
        setContent(state())

        composeTestRule.onNodeWithText("See all templates").performScrollTo().performClick()

        assertEquals(1, openedTemplates)
    }

    @Test
    fun `with no templates the template action stands in for the list`() {
        setContent(state().copy(templates = emptyList()))

        composeTestRule.onNodeWithText("YOUR TEMPLATES").assertDoesNotExist()
        composeTestRule.onNodeWithText("Start from template").performScrollTo().performClick()

        assertEquals(1, openedTemplates)
    }

    @Test
    fun `a template row reports which template it is`() {
        setContent(state())

        composeTestRule
            .onNodeWithContentDescription("Pull Day, 7 ex · ~50m, Strength")
            .performScrollTo()
            .performClick()

        assertEquals(listOf(2L), startedFromTemplate)
    }

    @Test
    fun `a workout already open takes every way into a new one out of service`() {
        setContent(state(resume = RUNNING))

        composeTestRule.onNodeWithText("START EMPTY SESSION").assertIsNotEnabled()
        composeTestRule.onNodeWithText("See all templates").assertIsNotEnabled()
        composeTestRule
            .onNodeWithContentDescription("Pull Day, 7 ex · ~50m, Strength")
            .assertIsNotEnabled()
        composeTestRule
            .onNodeWithText("Finish or discard the workout above before starting another.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `nothing open leaves them all live`() {
        setContent(state(resume = null))

        composeTestRule.onNodeWithText("START EMPTY SESSION").assertIsEnabled()
        composeTestRule.onNodeWithText("See all templates").assertIsEnabled()
        composeTestRule
            .onNodeWithContentDescription("Pull Day, 7 ex · ~50m, Strength")
            .assertIsEnabled()
    }

    @Test
    fun `a first launch is the quick-start actions and nothing else`() {
        setContent(HomeUiState(isLoading = false))

        composeTestRule.onNodeWithText("START EMPTY SESSION").assertIsDisplayed()
        composeTestRule.onNodeWithText("Start from template").assertIsDisplayed()
        composeTestRule.onNodeWithText("RESUME").assertDoesNotExist()
        composeTestRule.onNodeWithText("THIS WEEK").assertDoesNotExist()
        composeTestRule.onNodeWithText("LVL 1").assertDoesNotExist()
        composeTestRule.onNodeWithText("RECENT PR").assertDoesNotExist()
        composeTestRule.onNodeWithText("VOLUME · LAST 8 WEEKS").assertDoesNotExist()
        composeTestRule
            .onNodeWithText("Nothing logged yet. Start a session and your week fills in here.")
            .assertIsDisplayed()
    }

    @Test
    fun `nothing at all is drawn while the reads are still out`() {
        setContent(HomeUiState())

        composeTestRule.onNodeWithText("THIS WEEK").assertDoesNotExist()
        composeTestRule.onNodeWithText("QUICK START").assertDoesNotExist()
        composeTestRule.onNodeWithText("START EMPTY SESSION").assertDoesNotExist()
        composeTestRule
            .onNodeWithText("Nothing logged yet. Start a session and your week fills in here.")
            .assertDoesNotExist()
    }

    @Test
    fun `the week counts what was logged in it`() {
        setContent(state())

        composeTestRule.onNodeWithText("THIS WEEK").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 sessions").assertIsDisplayed()
    }

    @Test
    fun `a trained day announces the date and the count, a rest day says it was one`() {
        setContent(state())

        val monday = formatSessionDate(WEEK.first().date)
        val thursday = formatSessionDate(WEEK[3].date)

        composeTestRule.onNodeWithContentDescription("$monday, 1 session").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("$thursday, rest day").assertIsDisplayed()
    }

    @Test
    fun `a day the week has not reached is not a rest day`() {
        setContent(state())

        val sunday = formatSessionDate(WEEK.last().date)

        composeTestRule.onNodeWithContentDescription("$sunday, upcoming").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("$sunday, rest day").assertDoesNotExist()
    }

    @Test
    fun `the week card opens the sessions it is counting`() {
        setContent(state())

        composeTestRule.onNodeWithText("3 sessions").performClick()

        assertEquals(1, openedSessions)
    }

    @Test
    fun `the header is one sentence, not a level and a bare proportion`() {
        setContent(state())

        composeTestRule
            .onNodeWithContentDescription("Level 14, 91 points to the next level")
            .assertIsDisplayed()
    }

    @Test
    fun `nothing banked yet draws no header`() {
        setContent(state().copy(level = null))

        composeTestRule
            .onNodeWithContentDescription("point to the next level", substring = true)
            .assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription("points to the next level", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun `a running streak is drawn beside the week's count`() {
        setContent(state())

        composeTestRule.onNodeWithText("3 sessions").assertIsDisplayed()
        composeTestRule.onNodeWithText("12-week streak").assertIsDisplayed()
    }

    @Test
    fun `a streak that has lapsed is absent rather than zero`() {
        setContent(state().copy(week = WeekState(days = WEEK, sessionCount = 3, streak = null)))

        composeTestRule.onNodeWithText("3 sessions").assertIsDisplayed()
        composeTestRule.onNodeWithText("streak", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the recent record card names the lift, the kind and what it beat`() {
        setContent(state())

        composeTestRule.onNodeWithText("RECENT PR").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Deadlift, 1RM, 142 kg, Apr 27, +7 kg")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `the record card opens the list it is the newest of`() {
        setContent(state())

        composeTestRule
            .onNodeWithContentDescription("Deadlift", substring = true)
            .performScrollTo()
            .performClick()

        assertEquals(1, openedRecords)
    }

    @Test
    fun `the volume chart says what it holds rather than being an image`() {
        setContent(state())

        composeTestRule
            .onNodeWithContentDescription("Latest 28,400 kg", substring = true)
            .assertExists()
    }

    @Test
    fun `the volume card opens the stats behind it`() {
        setContent(state())

        composeTestRule
            .onNodeWithContentDescription("Latest 28,400 kg", substring = true)
            .performScrollTo()
            .performClick()

        assertEquals(1, openedStats)
    }

    @Test
    fun `a fortnight in draws the cards that have something to say and no others`() {
        setContent(
            HomeUiState(
                level = LevelState(level = 12, xpIntoLevel = 200, xpForLevel = 305),
                week = WeekState(days = WEEK, sessionCount = 3, streak = 3),
                templates = TEMPLATES,
                isLoading = false,
            ),
        )

        composeTestRule
            .onNodeWithContentDescription("Level 12, 105 points to the next level")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("3-week streak").assertIsDisplayed()
        composeTestRule.onNodeWithText("RECENT PR").assertDoesNotExist()
        composeTestRule.onNodeWithText("VOLUME · LAST 8 WEEKS").assertDoesNotExist()
    }

    private fun setContent(state: HomeUiState) {
        composeTestRule.setContent {
            TitanTheme {
                HomeScreen(
                    state = state,
                    onEvent = events::add,
                    onResumeSession = resumed::add,
                    onStartEmptySession = { startedEmpty++ },
                    onStartFromTemplates = { openedTemplates++ },
                    onStartFromTemplate = startedFromTemplate::add,
                    onOpenSessions = { openedSessions++ },
                    onOpenRecords = { openedRecords++ },
                    onOpenStats = { openedStats++ },
                    onOpenQuestLog = { openedQuestLog++ },
                )
            }
        }
    }

    /**
     * A settled Home with every card on it: the standing, a week and a streak, two templates, the last record broken
     * and eight weeks of volume.
     */
    private fun state(resume: ResumeState? = null) =
        HomeUiState(
            level = LevelState(level = 14, xpIntoLevel = 240, xpForLevel = 331),
            resume = resume,
            week = WeekState(days = WEEK, sessionCount = 3, streak = 12),
            templates = TEMPLATES,
            recentRecord = RECORD,
            volume = VOLUME,
            isLoading = false,
        )

    private companion object {
        /** The week of Monday 27 April 2026: trained Monday, Wednesday and Saturday. */
        val WEEK: List<WeekDay> = List(7) { offset ->
            val date = LocalDate.of(2026, 4, 27).plusDays(offset.toLong())
            WeekDay(
                date = date,
                sessionCount = if (offset in listOf(0, 2, 5)) 1 else 0,
                isToday = offset == 5,
                isFuture = offset > 5,
            )
        }

        /** 2026-04-27, midday UTC — safely the same calendar day in every zone CI may run in. */
        const val RECORD_ACHIEVED_AT = 1_777_291_200_000L

        /** A one-rep-max estimate on the deadlift, up 7 kg on the record it beat. */
        val RECORD = PersonalRecordEntry(
            record = PersonalRecord(
                id = 1L,
                exerciseId = 1L,
                workoutSetId = 1L,
                type = PrType.ESTIMATED_1RM,
                estimated1Rm = 142_000_000L,
                achievedAt = RECORD_ACHIEVED_AT,
            ),
            exerciseName = "Deadlift",
            previousValue = 135_000_000L,
            isRecent = false,
        )

        /** Eight weeks of volume, one of them a week off, in milligram-reps. */
        val VOLUME: List<WeeklyVolume> = listOf(
            18_400L,
            21_200L,
            19_800L,
            24_600L,
            0L,
            26_100L,
            31_800L,
            28_400L,
        ).mapIndexed { index, kilograms ->
            WeeklyVolume(
                weekStart = LocalDate.of(2026, 4, 27).minusWeeks((7 - index).toLong()),
                totalVolume = kilograms * 1_000_000L,
            )
        }

        val TEMPLATES: List<TemplateSummary> = listOf(
            TemplateSummary(
                template = WorkoutTemplate(
                    id = 1L,
                    name = "Push Day",
                    category = TemplateCategory.STRENGTH,
                ),
                exerciseCount = 8,
                estimatedDuration = 55.minutes,
            ),
            TemplateSummary(
                template = WorkoutTemplate(
                    id = 2L,
                    name = "Pull Day",
                    category = TemplateCategory.STRENGTH,
                ),
                exerciseCount = 7,
                estimatedDuration = 50.minutes,
            ),
        )

        val RUNNING = ResumeState(
            sessionId = 7L,
            name = "Push Day · Upper",
            startedAt = 1_777_803_240_000L,
            elapsed = 23.minutes + 14.seconds,
            loggedSets = 11,
            position = SessionPosition(exerciseName = "Bench press", setNumber = 3),
        )
    }
}
