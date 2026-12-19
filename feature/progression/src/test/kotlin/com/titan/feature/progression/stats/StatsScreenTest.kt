package com.titan.feature.progression.stats

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.titan.core.domain.model.RecordTally
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.stats.component.StatsExploreActions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The stats hub, driven from hand-built state. */
@RunWith(RobolectricTestRunner::class)
class StatsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<StatsEvent>()
    private val opened = mutableListOf<String>()

    @Test
    fun `every timeframe is offered, and the current one reads as taken`() {
        show(populated(timeframe = StatsTimeframe.QUARTER))

        listOf("7D", "30D", "90D", "1Y", "ALL").forEach { label ->
            composeTestRule.onNodeWithText(label).assertIsDisplayed()
        }
        composeTestRule.onNodeWithContentDescription("Last 90 days").assertIsSelected()
    }

    @Test
    fun `tapping a timeframe asks for that window`() {
        show(populated())

        composeTestRule.onNodeWithText("30D").performClick()

        assertEquals(listOf(StatsEvent.TimeframeSelected(StatsTimeframe.MONTH)), events)
    }

    @Test
    fun `each timeframe can be chosen`() {
        show(populated())

        StatsTimeframe.entries.forEach { timeframe ->
            composeTestRule.onNodeWithContentDescription(descriptionOf(timeframe)).performClick()
        }

        assertEquals(StatsTimeframe.entries.map(StatsEvent::TimeframeSelected), events)
    }

    @Test
    fun `a populated window draws the hero, the grid and the muscle map`() {
        show(populated())

        composeTestRule.onNodeWithText("30").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Sessions, 9 this period").performScrollTo()
        composeTestRule.onNodeWithContentDescription("PRs hit, 7 across 5 exercises").performScrollTo()
        composeTestRule.onNodeWithContentDescription("Chest, worked directly, 18 sets").performScrollTo()
    }

    @Test
    fun `the chart is announced as one readable series rather than as its marks`() {
        show(populated())

        composeTestRule
            .onNodeWithContentDescription("Cumulative volume, Apr to Apr.", substring = true)
            .assertExists()
    }

    @Test
    fun `the average per week shows its change against the previous period`() {
        show(populated())

        composeTestRule
            .onNodeWithContentDescription("Avg / week, 3 +0.4 vs prev")
            .performScrollTo()
    }

    @Test
    fun `an average session keeps its minutes past the hour`() {
        show(populated(trainingMillis = 5 * HOUR_MILLIS + 20 * MINUTE_MILLIS, sessions = 4))

        composeTestRule
            .onNodeWithContentDescription("Time lifted, 5h 1h 20m / session")
            .performScrollTo()
    }

    @Test
    fun `a user who has never trained is asked to log a first session, not shown a chart`() {
        show(empty(StatsEmptiness.FIRST_RUN))

        composeTestRule.onNodeWithText("No training logged yet").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Cumulative volume", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun `a lapsed user is offered a wider window rather than told to start training`() {
        show(empty(StatsEmptiness.QUIET_PERIOD))

        composeTestRule.onNodeWithText("Nothing in this window").assertIsDisplayed()
        composeTestRule.onNodeWithText("SHOW ALL TIME").performScrollTo().performClick()

        assertEquals(listOf(StatsEvent.TimeframeSelected(StatsTimeframe.ALL)), events)
    }

    @Test
    fun `an empty window still offers every way out of the hub`() {
        show(empty(StatsEmptiness.FIRST_RUN))

        composeTestRule.onNodeWithText("Quest log").performScrollTo()
        composeTestRule.onNodeWithText("Body measurements").performScrollTo()
    }

    @Test
    fun `nothing below the selector is drawn while the reads are in flight`() {
        show(StatsUiState())

        composeTestRule.onNodeWithText("90D").assertIsDisplayed()
        composeTestRule.onNodeWithText("No training logged yet").assertDoesNotExist()
        composeTestRule.onNodeWithText("Quest log").assertDoesNotExist()
    }

    @Test
    fun `every explore row opens its own destination`() {
        show(populated())

        listOf(
            "Personal records" to "records",
            "Exercise progression" to "exercise",
            "Quest log" to "quests",
            "Body measurements" to "measurements",
            "Training calendar" to "calendar",
        ).forEach { (label, destination) ->
            opened.clear()
            composeTestRule.onNodeWithText(label).performScrollTo().performClick()
            assertEquals(listOf(destination), opened)
        }
    }

    private fun show(state: StatsUiState) {
        composeTestRule.setContent {
            TitanTheme {
                StatsScreen(state = state, onEvent = events::add, actions = actions())
            }
        }
    }

    private fun actions() =
        StatsExploreActions(
            onOpenRecords = { opened += "records" },
            onOpenExerciseProgression = { opened += "exercise" },
            onOpenQuestLog = { opened += "quests" },
            onOpenMeasurements = { opened += "measurements" },
            onOpenCalendar = { opened += "calendar" },
        )

    private fun populated(
        timeframe: StatsTimeframe = StatsTimeframe.QUARTER,
        trainingMillis: Long = 4 * HOUR_MILLIS,
        sessions: Int = 9,
    ) = StatsUiState(
        timeframe = timeframe,
        isLoading = false,
        volume = VolumeState(
            total = 30_000_000L,
            weeks = listOf(
                weeklyVolume(week = 0, volume = 10_000_000L),
                weeklyVolume(week = 1, volume = 20_000_000L),
            ),
            changeRatio = 0.18,
        ),
        summary = SummaryState(
            sessions = sessions,
            averagePerWeek = 3.0,
            averageChange = 0.4,
            records = RecordTally(records = 7, exercises = 5),
            trainingMillis = trainingMillis,
        ),
        muscles = listOf(trained(id = 1, name = "CHEST", sets = 18)),
    )

    private fun empty(emptiness: StatsEmptiness) =
        StatsUiState(
            timeframe = StatsTimeframe.QUARTER,
            isLoading = false,
            emptiness = emptiness,
        )

    private fun weeklyVolume(
        week: Int,
        volume: Long,
    ) = com.titan.core.domain.model.WeeklyVolume(
        weekStart = java.time.LocalDate.of(2026, 4, 6).plusWeeks(week.toLong()),
        totalVolume = volume,
    )

    private fun descriptionOf(timeframe: StatsTimeframe): String =
        when (timeframe) {
            StatsTimeframe.WEEK -> "Last 7 days"
            StatsTimeframe.MONTH -> "Last 30 days"
            StatsTimeframe.QUARTER -> "Last 90 days"
            StatsTimeframe.YEAR -> "Last year"
            StatsTimeframe.ALL -> "All time"
        }

    private companion object {
        const val MINUTE_MILLIS = 60 * 1000L
        const val HOUR_MILLIS = 60 * MINUTE_MILLIS
    }
}
