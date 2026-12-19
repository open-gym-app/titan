package com.titan.feature.history.library

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.titan.core.domain.model.EquipmentType
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.library.component.LibraryFilterPanel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The filter sheet's contents, driven directly. */
@RunWith(RobolectricTestRunner::class)
class LibraryFilterPanelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ExerciseLibraryEvent>()
    private var doneCount = 0

    private fun setContent(state: ExerciseLibraryUiState = filters()) {
        composeTestRule.setContent {
            TitanTheme {
                LibraryFilterPanel(
                    state = state,
                    onEvent = events::add,
                    onDone = { doneCount++ },
                )
            }
        }
    }

    @Test
    fun `both vocabularies are headed and shown whole`() {
        setContent()

        composeTestRule.onNodeWithText("MUSCLE").assertIsDisplayed()
        composeTestRule.onNodeWithText("EQUIPMENT").assertIsDisplayed()

        composeTestRule.onNodeWithText("TRICEPS").assertIsDisplayed()
        composeTestRule.onNodeWithText("CABLE").assertIsDisplayed()
    }

    @Test
    fun `the muscle section offers a way back to everything`() {
        setContent(filters().copy(selectedMuscleGroupId = CHEST.id))

        composeTestRule.onNodeWithText("ALL").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.MuscleFilterSelected(null)), events)
    }

    @Test
    fun `the done button says how many exercises are left`() {
        setContent(filters().copy(matchCount = 12))

        composeTestRule.onNodeWithText("Show 12 exercises").performClick()

        assertEquals(1, doneCount)
        assertEquals(emptyList<ExerciseLibraryEvent>(), events)
    }

    @Test
    fun `tapping a muscle chip reports it`() {
        setContent()

        composeTestRule.onNodeWithText("LATS").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.MuscleFilterSelected(LATS.id)), events)
    }

    @Test
    fun `tapping the selected muscle chip clears the filter`() {
        setContent(filters().copy(selectedMuscleGroupId = LATS.id))

        composeTestRule.onNodeWithText("LATS").performClick()

        assertTrue(ExerciseLibraryEvent.MuscleFilterSelected(null) in events)
    }

    @Test
    fun `tapping an equipment chip reports a toggle`() {
        setContent()

        composeTestRule.onNodeWithText("BARBELL").performClick()

        assertEquals(
            listOf(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.BARBELL)),
            events,
        )
    }

    @Test
    fun `clearing drops both chip filters and leaves the search alone`() {
        setContent(
            filters().copy(
                query = "bench",
                selectedMuscleGroupId = CHEST.id,
                selectedEquipment = setOf(EquipmentType.BARBELL),
            ),
        )

        composeTestRule.onNodeWithText("CLEAR").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.FiltersReset), events)
    }

    @Test
    fun `negative - there is nothing to clear when no chip is on`() {
        setContent(filters().copy(query = "bench"))

        composeTestRule.onNodeWithText("CLEAR").assertDoesNotExist()
    }

    private fun filters() =
        ExerciseLibraryUiState(
            muscleGroups = TAXONOMY,
            equipmentTypes = listOf(EquipmentType.BARBELL, EquipmentType.CABLE),
            catalogueSize = CATALOGUE.size,
            matchCount = CATALOGUE.size,
            isLoading = false,
        )
}
