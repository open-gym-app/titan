package com.titan.feature.history.library

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.model.EquipmentType
import com.titan.feature.history.afterProcessDeath
import com.titan.feature.history.exercise.ExerciseDraft
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The library ViewModel against an in-memory catalogue. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseLibraryViewModelTest {

    private val exercises = catalogueRepository()
    private val records = FakePersonalRecordRepository()

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        exerciseRepository: FakeExerciseRepository = exercises,
        personalRecordRepository: FakePersonalRecordRepository = records,
    ): ExerciseLibraryViewModel {
        val viewModel = ExerciseLibraryViewModel(savedState, exerciseRepository, personalRecordRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    @Test
    fun `the whole catalogue lists, grouped by prime mover`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertEquals(listOf("CHEST", "LATS"), state.sections.map { it.muscleGroup?.name })
            assertEquals(listOf("Bench press", "Cable fly"), state.sections[0].exercises.map { it.exercise.name })
            assertEquals(CATALOGUE.size, state.catalogueSize)
            assertEquals(CATALOGUE.size, state.matchCount)
            assertFalse(state.hasFilters)
        }

    @Test
    fun `the library is loading until the catalogue read comes back, not merely empty`() =
        runTest {
            exercises.withholdCatalogue()
            val viewModel = viewModel()

            val loading = viewModel.uiState.value
            assertTrue(loading.isLoading)
            assertTrue(loading.sections.isEmpty())
            assertEquals(0, loading.catalogueSize)

            exercises.releaseCatalogue()

            val loaded = viewModel.uiState.value
            assertFalse(loaded.isLoading)
            assertEquals(CATALOGUE.size, loaded.catalogueSize)
        }

    @Test
    fun `the filter vocabularies come from the taxonomy and from what the catalogue holds`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(TAXONOMY, state.muscleGroups)
            assertEquals(
                listOf(EquipmentType.BARBELL, EquipmentType.BODYWEIGHT, EquipmentType.CABLE),
                state.equipmentTypes,
            )
        }

    @Test
    fun `a record reaches the row it belongs to and no other`() =
        runTest {
            val viewModel = viewModel(
                personalRecordRepository = FakePersonalRecordRepository(listOf(BENCH_RECORD)),
            )

            val rows = viewModel.uiState.value.sections.flatMap { it.exercises }

            assertEquals(BENCH_RECORD, rows.first { it.exercise.id == BENCH.id }.record)
            assertNull(rows.first { it.exercise.id == FLY.id }.record)
        }

    @Test
    fun `the search narrows the list`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("fly"))

            val state = viewModel.uiState.value
            assertEquals(listOf("Cable fly"), state.sections.flatMap { it.exercises }.map { it.exercise.name })
            assertEquals(1, state.matchCount)
            assertEquals(CATALOGUE.size, state.catalogueSize)
            assertTrue(state.hasFilters)
        }

    @Test
    fun `the muscle filter matches secondary movers`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(TRICEPS.id))

            val state = viewModel.uiState.value
            assertEquals(listOf("CHEST"), state.sections.map { it.muscleGroup?.name })
            assertEquals(listOf("Bench press"), state.sections.single().exercises.map { it.exercise.name })
        }

    @Test
    fun `the equipment filter admits several kinds at once`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.BARBELL))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))

            assertEquals(2, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `toggling an equipment chip twice clears it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.BARBELL))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.BARBELL))

            assertEquals(emptySet<EquipmentType>(), viewModel.uiState.value.selectedEquipment)
            assertEquals(CATALOGUE.size, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `search, muscle and equipment combine as an intersection`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("e"))
            viewModel.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(CHEST.id))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))

            assertEquals(
                listOf("Cable fly"),
                viewModel.uiState.value.sections.flatMap { it.exercises }.map { it.exercise.name },
            )
        }

    @Test
    fun `an intersection that matches nothing leaves no sections`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(LATS.id))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))

            val state = viewModel.uiState.value
            assertEquals(emptyList<ExerciseSection>(), state.sections)
            assertEquals(0, state.matchCount)
            assertTrue(state.hasFilters)
        }

    @Test
    fun `the no-results way out drops all three at once`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("fly"))
            viewModel.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(CHEST.id))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))

            viewModel.onEvent(ExerciseLibraryEvent.SearchAndFiltersCleared)

            val state = viewModel.uiState.value
            assertFalse(state.hasFilters)
            assertEquals(CATALOGUE.size, state.matchCount)
        }

    @Test
    fun `the filter sheet's clear drops the chips and keeps the search`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("fly"))
            viewModel.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(CHEST.id))
            viewModel.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))

            viewModel.onEvent(ExerciseLibraryEvent.FiltersReset)

            val state = viewModel.uiState.value
            assertFalse(state.hasChipFilters)
            assertEquals("fly", state.query)
            assertTrue(state.hasFilters)
        }

    @Test
    fun `the selection keeps the order it was picked in`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(PULL_UP.id))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id))

            assertEquals(listOf(PULL_UP.id, BENCH.id), viewModel.uiState.value.selection)
        }

    @Test
    fun `tapping a selected exercise again removes it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id))

            assertEquals(emptyList<Long>(), viewModel.uiState.value.selection)
        }

    @Test
    fun `an exercise added from its detail screen joins the selection without toggling it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseSelected(PULL_UP.id))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseSelected(BENCH.id))

            assertEquals(listOf(BENCH.id, PULL_UP.id), viewModel.uiState.value.selection)
        }

    @Test
    fun `an exclusive pick moves the choice rather than adding to it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id, exclusive = true))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(PULL_UP.id, exclusive = true))

            assertEquals(listOf(PULL_UP.id), viewModel.uiState.value.selection)
        }

    @Test
    fun `unticking the exclusive pick empties the selection`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id, exclusive = true))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id, exclusive = true))

            assertEquals(emptyList<Long>(), viewModel.uiState.value.selection)
        }

    @Test
    fun `an exclusive add from the detail screen replaces the pick too`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id, exclusive = true))
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseSelected(PULL_UP.id, exclusive = true))

            assertEquals(listOf(PULL_UP.id), viewModel.uiState.value.selection)
        }

    @Test
    fun `a selection survives the filters that hid it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.ExerciseToggled(BENCH.id))

            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("pull"))

            assertEquals(listOf(BENCH.id), viewModel.uiState.value.selection)
        }

    @Test
    fun `the form opens empty and closes on request`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            assertEquals(ExerciseDraft(), viewModel.uiState.value.draft)

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseDismissed)
            assertNull(viewModel.uiState.value.draft)
        }

    @Test
    fun `a created exercise joins the list and its search results`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(
                        name = "Hammer incline press",
                        equipment = EquipmentType.MACHINE,
                        primaryMuscleGroupId = CHEST.id,
                    ),
                ),
            )

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            val state = viewModel.uiState.value
            assertNull(state.draft)
            assertEquals(ExerciseLibraryMessage.EXERCISE_CREATED, state.message)
            assertEquals(CATALOGUE.size + 1, state.catalogueSize)
            val chest = state.sections.single { it.muscleGroup?.name == "CHEST" }
            assertTrue(chest.exercises.any { it.exercise.name == "Hammer incline press" })
            assertTrue(chest.exercises.single { it.exercise.name == "Hammer incline press" }.exercise.isCustom)
        }

    @Test
    fun `a created exercise is findable by search`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id),
                ),
            )
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            viewModel.onEvent(ExerciseLibraryEvent.QueryChanged("zercher"))

            assertEquals(1, viewModel.uiState.value.matchCount)
        }

    @Test
    fun `a name the catalogue already holds is flagged before the save is attempted`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)

            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(
                        name = "bench press",
                        equipment = EquipmentType.BARBELL,
                        primaryMuscleGroupId = CHEST.id,
                    ),
                ),
            )

            val draft = viewModel.uiState.value.draft
            assertNotNull(draft)
            assertTrue(draft!!.isDuplicateName)
            assertFalse(draft.canSave)
        }

    @Test
    fun `the same name on different equipment is not a duplicate`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)

            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(
                        name = "Bench press",
                        equipment = EquipmentType.DUMBBELL,
                        primaryMuscleGroupId = CHEST.id,
                    ),
                ),
            )

            assertFalse(viewModel.uiState.value.draft!!.isDuplicateName)
        }

    @Test
    fun `an incomplete draft is not written`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseChanged(ExerciseDraft(name = "No muscle")))

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            assertEquals(CATALOGUE.size, viewModel.uiState.value.catalogueSize)
            assertNotNull(viewModel.uiState.value.draft)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `a failed write keeps the form up with what was typed still in it`() =
        runTest {
            exercises.insertFailure = IllegalStateException("disk full")
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id),
                ),
            )

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            val state = viewModel.uiState.value
            val draft = state.draft!!
            assertEquals("Zercher squat", draft.name)
            assertTrue(draft.saveFailed)
            assertNull(state.message)
            assertFalse(draft.isSaving)
        }

    @Test
    fun `editing after a failed write clears the failure`() =
        runTest {
            exercises.insertFailure = IllegalStateException("disk full")
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            val draft = ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id)
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseChanged(draft))
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)
            assertTrue(viewModel.uiState.value.draft!!.saveFailed)

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseChanged(draft.copy(name = "Zercher squats")))

            assertFalse(viewModel.uiState.value.draft!!.saveFailed)
        }

    @Test
    fun `a form dismissed while the write is in flight does not come back when it fails`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            exercises.insertGate = gate
            exercises.insertFailure = IllegalStateException("disk full")
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id),
                ),
            )
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseDismissed)
            gate.complete(Unit)

            val state = viewModel.uiState.value
            assertNull(state.draft)
            assertEquals(ExerciseLibraryMessage.SAVE_FAILED, state.message)
        }

    @Test
    fun `a message is shown once and then forgotten`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            viewModel.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id),
                ),
            )
            viewModel.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)

            viewModel.onEvent(ExerciseLibraryEvent.MessageShown)

            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `the search, the filters and the selection come back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            before.onEvent(ExerciseLibraryEvent.QueryChanged("fly"))
            before.onEvent(ExerciseLibraryEvent.MuscleFilterSelected(CHEST.id))
            before.onEvent(ExerciseLibraryEvent.EquipmentFilterToggled(EquipmentType.CABLE))
            before.onEvent(ExerciseLibraryEvent.ExerciseToggled(FLY.id, exclusive = false))

            val state = viewModel(savedState = handle.afterProcessDeath()).uiState.value

            assertEquals("fly", state.query)
            assertEquals(CHEST.id, state.selectedMuscleGroupId)
            assertEquals(setOf(EquipmentType.CABLE), state.selectedEquipment)
            assertEquals(listOf(FLY.id), state.selection)
        }

    @Test
    fun `a half-typed new exercise comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            before.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            before.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squ", primaryMuscleGroupId = CHEST.id),
                ),
            )

            val draft = viewModel(savedState = handle.afterProcessDeath()).uiState.value.draft

            assertNotNull(draft)
            assertEquals("Zercher squ", draft!!.name)
            assertEquals(CHEST.id, draft.primaryMuscleGroupId)
        }

    @Test
    fun `a write that was in flight when the process died does not come back inert`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val handle = SavedStateHandle()
            exercises.insertGate = gate
            val before = viewModel(savedState = handle)
            before.onEvent(ExerciseLibraryEvent.NewExerciseRequested)
            before.onEvent(
                ExerciseLibraryEvent.NewExerciseChanged(
                    ExerciseDraft(name = "Zercher squat", primaryMuscleGroupId = CHEST.id),
                ),
            )
            before.onEvent(ExerciseLibraryEvent.NewExerciseSubmitted)
            assertTrue(before.uiState.value.draft!!.isSaving)

            val draft = viewModel(savedState = handle.afterProcessDeath()).uiState.value.draft!!

            assertFalse(draft.isSaving)
            assertTrue(draft.canSave)

            gate.complete(Unit)
        }
}
