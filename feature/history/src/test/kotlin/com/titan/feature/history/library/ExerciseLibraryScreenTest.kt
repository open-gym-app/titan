package com.titan.feature.history.library

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.ui.theme.TitanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The library screen, driven from hand-built states. */
@RunWith(RobolectricTestRunner::class)
class ExerciseLibraryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ExerciseLibraryEvent>()

    /** The library as the Library tab draws it: no back arrow, and the shell's bars around it. */
    private fun setContent(
        state: ExerciseLibraryUiState = browsing(),
        onExerciseClick: ((Long) -> Unit)? = null,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                ExerciseLibraryScreen(
                    state = state,
                    onEvent = events::add,
                    onExerciseClick = onExerciseClick,
                )
            }
        }
    }

    /** The same screen as the picker: its own top bar, a way back, and a confirm bar. */
    private fun setPicker(
        state: ExerciseLibraryUiState = browsing(),
        onExerciseClick: ((Long) -> Unit)? = null,
        onSelectionConfirmed: (List<Long>) -> Unit = {},
        onBack: () -> Unit = {},
        singleSelection: Boolean = false,
    ) {
        composeTestRule.setContent {
            TitanTheme {
                ExerciseLibraryScreen(
                    state = state,
                    onEvent = events::add,
                    onBack = onBack,
                    selecting = true,
                    singleSelection = singleSelection,
                    onExerciseClick = onExerciseClick,
                    onSelectionConfirmed = onSelectionConfirmed,
                )
            }
        }
    }

    @Test
    fun `sections are headed by their muscle group and their count`() {
        setContent()

        composeTestRule.onNodeWithText("CHEST · 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bench press").assertIsDisplayed()

        library().performScrollToNode(hasText("LATS · 1"))
        composeTestRule.onNodeWithText("LATS · 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pull-up").assertIsDisplayed()
    }

    @Test
    fun `the count in the header is the size of the catalogue when nothing is filtered`() {
        setContent()

        composeTestRule.onNodeWithText("3 EXERCISES").assertIsDisplayed()
    }

    @Test
    fun `a filtered library says how much of it is left`() {
        setContent(browsing().copy(query = "fly", matchCount = 1))

        composeTestRule.onNodeWithText("1 OF 3").assertIsDisplayed()
    }

    @Test
    fun `a record is drawn on the row it belongs to`() {
        setContent(browsing(record = BENCH_RECORD))

        composeTestRule
            .onNodeWithContentDescription("Personal record, Heaviest, 92 kg")
            .assertIsDisplayed()
    }

    @Test
    fun `an exercise the catalogue links to nothing is still listed`() {
        setContent(
            browsing().copy(
                sections = listOf(
                    ExerciseSection(muscleGroup = null, exercises = listOf(LibraryExercise(BENCH))),
                ),
            ),
        )

        composeTestRule.onNodeWithText("OTHER · 1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bench press").assertIsDisplayed()
    }

    @Test
    fun `the controls are two buttons rather than a screenful of chrome`() {
        setContent()

        composeTestRule.onNodeWithContentDescription(SEARCH).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(FILTERS).assertIsDisplayed()

        composeTestRule.onNodeWithText("Search exercises…").assertDoesNotExist()
        composeTestRule.onNodeWithText("MUSCLE").assertDoesNotExist()
    }

    @Test
    fun `the search button opens a box that reports what is typed`() {
        setContent()

        composeTestRule.onNodeWithContentDescription(SEARCH).performClick()
        composeTestRule.onNodeWithText("Search exercises…").performTextInput("fly")

        assertEquals(listOf(ExerciseLibraryEvent.QueryChanged("fly")), events)
    }

    @Test
    fun `closing the search box empties it rather than hiding what it holds`() {
        setContent(browsing().copy(query = "fly"))

        composeTestRule.onNodeWithContentDescription(SEARCH).performClick()
        composeTestRule.onNodeWithText("fly").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription(SEARCH).performClick()

        assertEquals(listOf(ExerciseLibraryEvent.QueryChanged("")), events)
        composeTestRule.onNodeWithText("Search exercises…").assertDoesNotExist()
    }

    @Test
    fun `opening the search box puts the caret in it`() {
        setContent()

        composeTestRule.onNodeWithContentDescription(SEARCH).performClick()

        composeTestRule.onNodeWithText("Search exercises…").assertIsFocused()
    }

    @Test
    fun `coming back to the tab restores the open box without the keyboard`() {
        val restoration = StateRestorationTester(composeTestRule)
        restoration.setContent {
            TitanTheme {
                ExerciseLibraryScreen(state = browsing(), onEvent = events::add)
            }
        }

        composeTestRule.onNodeWithContentDescription(SEARCH).performClick()
        composeTestRule.onNodeWithText("Search exercises…").assertIsFocused()

        restoration.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText("Search exercises…").assertIsDisplayed()
        composeTestRule.onNodeWithText("Search exercises…").assertIsNotFocused()
    }

    @Test
    fun `the filter button opens the sheet with every filter in it`() {
        setContent()

        composeTestRule.onNodeWithContentDescription(FILTERS).performClick()

        composeTestRule.onNodeWithText("MUSCLE").assertIsDisplayed()
        composeTestRule.onNodeWithText("EQUIPMENT").assertIsDisplayed()
        composeTestRule.onNodeWithText("LATS").assertIsDisplayed()
    }

    @Test
    fun `a filtered library with no matches offers a way out`() {
        setContent(
            browsing().copy(query = "sumo", sections = emptyList(), matchCount = 0),
        )

        composeTestRule.onNodeWithText("Nothing matches").assertIsDisplayed()
        composeTestRule.onNodeWithText("CLEAR FILTERS").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.SearchAndFiltersCleared), events)
    }

    @Test
    fun `an empty catalogue says so rather than blaming the filters`() {
        setContent(ExerciseLibraryUiState(isLoading = false))

        composeTestRule.onNodeWithText("The library is empty").assertIsDisplayed()
    }

    @Test
    fun `nothing is drawn while the first read is in flight`() {
        setContent(ExerciseLibraryUiState())

        composeTestRule.onNodeWithText("The library is empty").assertDoesNotExist()
        composeTestRule.onNodeWithText("Nothing matches").assertDoesNotExist()
    }

    @Test
    fun `tapping a row in browse mode opens the exercise`() {
        val opened = mutableListOf<Long>()
        setContent(onExerciseClick = opened::add)

        composeTestRule.onNodeWithText("Bench press").performClick()

        assertEquals(listOf(BENCH.id), opened)
    }

    @Test
    fun `the new exercise action opens the form`() {
        setContent()

        composeTestRule.onNodeWithText("+ NEW").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.NewExerciseRequested), events)
    }

    @Test
    fun `tapping a row in selection mode toggles it rather than opening it`() {
        val opened = mutableListOf<Long>()
        setPicker(onExerciseClick = opened::add)

        composeTestRule.onNodeWithText("Bench press").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.ExerciseToggled(BENCH.id)), events)
        assertEquals(emptyList<Long>(), opened)
    }

    @Test
    fun `the picker offers a second way into an exercise, since the row is the checkbox`() {
        val opened = mutableListOf<Long>()
        setPicker(onExerciseClick = opened::add)

        composeTestRule.onNodeWithContentDescription("Details of Bench press").performClick()

        assertEquals(listOf(BENCH.id), opened)
        assertEquals(emptyList<ExerciseLibraryEvent>(), events)
    }

    @Test
    fun `negative - a picker with nowhere to send the user draws no details button`() {
        setPicker()

        composeTestRule.onNodeWithContentDescription("Details of Bench press").assertDoesNotExist()
    }

    @Test
    fun `the confirm bar counts the selection and hands it back in pick order`() {
        val confirmed = mutableListOf<List<Long>>()
        setPicker(
            state = browsing().copy(selection = listOf(PULL_UP.id, BENCH.id)),
            onSelectionConfirmed = confirmed::add,
        )

        composeTestRule.onNodeWithText("Add 2 exercises").performClick()

        assertEquals(listOf(listOf(PULL_UP.id, BENCH.id)), confirmed)
    }

    @Test
    fun `the confirm bar is inert with nothing selected`() {
        setPicker()

        composeTestRule.onNodeWithText("2 SELECTED").assertDoesNotExist()
        composeTestRule.onNodeWithText("Select exercises").assertIsNotEnabled()
    }

    @Test
    fun `selection mode says what it is for`() {
        setPicker(state = browsing().copy(selection = listOf(BENCH.id)))

        composeTestRule.onNodeWithText("Add exercises").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 SELECTED").assertIsDisplayed()
    }

    @Test
    fun `a picker filling one slot asks for one exercise`() {
        setPicker(singleSelection = true)

        composeTestRule.onNodeWithText("Bench press").performClick()

        assertEquals(
            listOf(ExerciseLibraryEvent.ExerciseToggled(BENCH.id, exclusive = true)),
            events,
        )
    }

    @Test
    fun `filling one slot says it is a swap rather than an addition`() {
        setPicker(state = browsing().copy(selection = listOf(BENCH.id)), singleSelection = true)

        composeTestRule.onNodeWithText("Swap exercise").assertIsDisplayed()
        composeTestRule.onNodeWithText("Swap it in").assertIsEnabled()
        composeTestRule.onNodeWithText("Add exercises").assertDoesNotExist()
        composeTestRule.onNodeWithText("Add 1 exercise").assertDoesNotExist()
    }

    @Test
    fun `a slot with nothing chosen for it yet cannot be confirmed`() {
        setPicker(singleSelection = true)

        composeTestRule.onNodeWithText("Select a replacement").assertIsNotEnabled()
    }

    @Test
    fun `the rows of a one-slot picker are a single choice`() {
        setPicker(state = browsing().copy(selection = listOf(BENCH.id)), singleSelection = true)

        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        composeTestRule.onNode(hasText("Bench press") and radio).assertIsDisplayed()
    }

    @Test
    fun `the picker has a way back and the tab does not`() {
        setPicker()

        composeTestRule.onNodeWithContentDescription(BACK).assertIsDisplayed()
    }

    @Test
    fun `negative - the tab draws no back button`() {
        setContent()

        composeTestRule.onNodeWithContentDescription(BACK).assertDoesNotExist()
    }

    /** The list itself. */
    private fun library() = composeTestRule.onAllNodes(hasScrollAction()).onFirst()

    private fun browsing(record: PersonalRecord? = null) =
        ExerciseLibraryUiState(
            muscleGroups = TAXONOMY,
            equipmentTypes = listOf(EquipmentType.BARBELL, EquipmentType.CABLE),
            sections = listOf(
                ExerciseSection(
                    muscleGroup = CHEST,
                    exercises = listOf(
                        LibraryExercise(BENCH, CATALOGUE_LINKS.getValue(BENCH.id), record),
                        LibraryExercise(FLY, CATALOGUE_LINKS.getValue(FLY.id)),
                    ),
                ),
                ExerciseSection(
                    muscleGroup = LATS,
                    exercises = listOf(LibraryExercise(PULL_UP, CATALOGUE_LINKS.getValue(PULL_UP.id))),
                ),
            ),
            catalogueSize = CATALOGUE.size,
            matchCount = CATALOGUE.size,
            isLoading = false,
        )

    private companion object {
        /** By the description a screen reader reads. */
        const val BACK = "Back"
        const val SEARCH = "Search"
        const val FILTERS = "Filters"
    }
}
