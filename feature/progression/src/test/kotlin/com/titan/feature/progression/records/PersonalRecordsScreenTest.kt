package com.titan.feature.progression.records

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.paceOf
import com.titan.core.ui.theme.TitanTheme
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The records list, driven by hand-built state. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PersonalRecordsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<PersonalRecordsEvent>()
    private val opened = mutableListOf<Long>()

    @Test
    fun `lists every record with its exercise, kind, figure and improvement`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule
            .onNodeWithContentDescription("Bench press, Heaviest, 92 kg, Apr 21, New, +12 kg")
            .assertIsDisplayed()
    }

    @Test
    fun `a first record of its kind shows no improvement`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule
            .onNodeWithContentDescription("Bench press, Most reps, 12 reps, Apr 21, New")
            .assertIsDisplayed()
    }

    @Test
    fun `a record whose exercise is gone still lists, under a fallback name`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule
            .onNodeWithContentDescription("Removed exercise", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `the header counts every record, whatever the filter`() {
        setContent(PersonalRecordsUiState(filter = PrType.MAX_REPS, totalRecords = 4, isLoading = false))

        composeTestRule.onNodeWithText("4 RECORDS").assertIsDisplayed()
    }

    @Test
    fun `every record type has a chip, including the timed ones`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule.onNodeWithText("All", ignoreCase = true).assertIsDisplayed()
        val chips = composeTestRule.onNode(
            hasScrollToKeyAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange),
        )
        mapOf(
            PrType.MAX_WEIGHT to "Heaviest",
            PrType.MAX_REPS to "Most reps",
            PrType.MAX_VOLUME to "Most volume",
            PrType.ESTIMATED_1RM to "1RM",
            PrType.MAX_DISTANCE to "Furthest",
            PrType.BEST_PACE to "Fastest",
            PrType.MAX_DURATION to "Longest",
            PrType.MAX_WEIGHTED_HOLD to "Weighted hold",
        ).forEach { (type, label) ->
            chips.performScrollToKey(type.name)
            composeTestRule.onNodeWithText(label, ignoreCase = true).assertIsDisplayed()
        }
    }

    @Test
    fun `a timed record reads in its exercise's own terms, and improves by its pace`() {
        setContent(
            state = PersonalRecordsUiState(totalRecords = 3, isLoading = false),
            entries = timedEntries(),
        )

        composeTestRule
            .onNodeWithContentDescription("Running, Outdoor, Best pace, 5:10 /km", substring = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Running, Outdoor", substring = true)
            .assertContentDescriptionContains("\u22120:17 /km", substring = true)
        composeTestRule
            .onNodeWithContentDescription("Bicycling, Top speed, 30.0 km/h", substring = true)
            .assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Plank, Weighted hold, 1:30 · +20 kg", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun `choosing a chip reports the kind it stands for`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule.onNodeWithText("Most reps", ignoreCase = true).performClick()

        assertEquals(listOf(PersonalRecordsEvent.FilterSelected(PrType.MAX_REPS)), events)
    }

    @Test
    fun `the all chip clears the filter`() {
        setContent(PersonalRecordsUiState(filter = PrType.MAX_REPS, totalRecords = 4, isLoading = false))

        composeTestRule.onNodeWithText("All", ignoreCase = true).performClick()

        assertEquals(listOf(PersonalRecordsEvent.FilterSelected(null)), events)
    }

    @Test
    fun `tapping a record opens the exercise it was set on`() {
        setContent(PersonalRecordsUiState(totalRecords = 4, isLoading = false))

        composeTestRule.onNodeWithContentDescription("Back squat", substring = true).performClick()

        assertEquals(listOf(2L), opened)
    }

    @Test
    fun `a user with no records is told to go and train`() {
        setContent(
            state = PersonalRecordsUiState(totalRecords = 0, isLoading = false),
            entries = emptyList(),
        )

        composeTestRule.onNodeWithText("No records yet").assertIsDisplayed()
    }

    @Test
    fun `a filter that matches nothing is a different message`() {
        setContent(
            state = PersonalRecordsUiState(filter = PrType.BEST_PACE, totalRecords = 4, isLoading = false),
            entries = emptyList(),
        )

        composeTestRule.onNodeWithText("Nothing of that kind yet").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("No records yet").assertCountEquals(0)
    }

    @Test
    fun `a page that could not be read says so, and offers a way to ask again`() {
        setContent(
            state = PersonalRecordsUiState(totalRecords = 4, isLoading = false),
            entries = emptyList(),
            refresh = LoadState.Error(IllegalStateException("the store said no")),
        )

        composeTestRule.onNodeWithText("Could not load your records").assertIsDisplayed()
        composeTestRule.onNodeWithText("TRY AGAIN").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Nothing of that kind yet").assertCountEquals(0)
    }

    @Test
    fun `a user with no records is told to train, even if the page also failed`() {
        setContent(
            state = PersonalRecordsUiState(totalRecords = 0, isLoading = false),
            entries = emptyList(),
            refresh = LoadState.Error(IllegalStateException("the store said no")),
        )

        composeTestRule.onNodeWithText("No records yet").assertIsDisplayed()
    }

    @Test
    fun `a page that failed below the rows leaves the rows and adds a footer`() {
        setContent(
            state = PersonalRecordsUiState(totalRecords = 4, isLoading = false),
            append = LoadState.Error(IllegalStateException("the store said no")),
        )

        composeTestRule.onNodeWithText("Could not load more records.").assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Bench press, Heaviest, 92 kg, Apr 21, New, +12 kg")
            .assertIsDisplayed()
    }

    /** A run, a ride and a hold, each the newest of its kind. */
    private fun timedEntries(): List<PersonalRecordEntry> {
        fun entry(
            id: Long,
            name: String,
            record: PersonalRecord,
            previous: Long?,
        ) = PersonalRecordEntry(
            record = record.copy(id = id, exerciseId = id, workoutSetId = id, achievedAt = 1_776_729_600_000L),
            exerciseName = name,
            previousValue = previous,
            isRecent = true,
        )
        val blank = aRecord(exerciseId = 0, workoutSetId = 0, type = PrType.BEST_PACE)
        return listOf(
            entry(
                id = 11,
                name = "Running, Outdoor",
                record = blank.copy(distance = 1_000_000, duration = 3_100),
                previous = paceOf(durationSeconds = 1_634, distanceCentimetres = 500_000),
            ),
            entry(
                id = 12,
                name = "Bicycling",
                record = blank.copy(distance = 4_000_000, duration = 4_800, paceStyle = PaceStyle.SPEED),
                previous = null,
            ),
            entry(
                id = 13,
                name = "Plank",
                record = blank.copy(type = PrType.MAX_WEIGHTED_HOLD, weight = 20_000_000L * 90, duration = 90),
                previous = null,
            ),
        )
    }

    private fun setContent(
        state: PersonalRecordsUiState,
        entries: List<PersonalRecordEntry> = previewRecordEntries(),
        refresh: LoadState = LoadState.NotLoading(endOfPaginationReached = true),
        append: LoadState = LoadState.NotLoading(endOfPaginationReached = true),
    ) {
        composeTestRule.setContent {
            TitanTheme {
                PersonalRecordsScreen(
                    state = state,
                    records = flowOf(
                        PagingData.from(
                            data = entries,
                            sourceLoadStates = LoadStates(
                                refresh = refresh,
                                prepend = LoadState.NotLoading(endOfPaginationReached = true),
                                append = append,
                            ),
                        ),
                    ),
                    onEvent = events::add,
                    onBack = {},
                    onOpenExercise = opened::add,
                )
            }
        }
    }
}
