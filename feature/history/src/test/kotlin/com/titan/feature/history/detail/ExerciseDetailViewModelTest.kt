package com.titan.feature.history.detail

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakePersonalRecordRepository
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.feature.history.afterProcessDeath
import com.titan.feature.history.exercise.ExerciseDraft
import com.titan.feature.history.library.CHEST
import com.titan.feature.history.library.LATS
import com.titan.feature.history.library.TAXONOMY
import com.titan.feature.history.library.TRICEPS
import com.titan.feature.history.sessions.FakeSessionStore
import com.titan.feature.history.sessions.loggedSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/** The detail ViewModel against an in-memory catalogue. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExerciseDetailViewModelTest {

    /** No records seeded: the default for every test that is not about the bests section. */
    private val personalRecords = FakePersonalRecordRepository()

    /** No history seeded, and no workout running: the next-target card is absent by default. */
    private val history = FakeProgressionRepository()
    private val sessions = FakeSessionStore()
    private val preferences = FakeUserPreferencesRepository()

    private val repository = FakeExerciseRepository(
        exercises = listOf(DETAIL_BENCH, DETAIL_CUSTOM),
        links = mapOf(
            DETAIL_BENCH.id to DETAIL_BENCH_LINKS,
            DETAIL_CUSTOM.id to DETAIL_CUSTOM_LINKS,
        ),
        taxonomy = TAXONOMY,
    )

    @Before
    fun setUpMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() = Dispatchers.resetMain()

    /** The ViewModel for one exercise, with its state already flowing. */
    private fun TestScope.viewModel(
        exerciseId: Long,
        records: FakePersonalRecordRepository = personalRecords,
        savedState: SavedStateHandle =
            SavedStateHandle(mapOf("exerciseId" to exerciseId, "addToSession" to false)),
    ): ExerciseDetailViewModel {
        val viewModel = ExerciseDetailViewModel(
            savedStateHandle = savedState,
            exerciseRepository = repository,
            personalRecordRepository = records,
            sessionRepository = sessions,
            nextLoad = NextLoadUseCase(history, repository, preferences),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    @Test
    fun `the exercise and its links load, primary movers first`() =
        runTest {
            val state = viewModel(DETAIL_BENCH.id).uiState.value

            assertFalse(state.isLoading)
            assertEquals(DETAIL_BENCH, state.exercise)
            assertEquals(listOf(CHEST), state.primaryMuscles)
            assertEquals(listOf(TRICEPS), state.secondaryMuscles)
        }

    @Test
    fun `the how-to is split into steps, with blank lines dropped`() =
        runTest {
            val state = viewModel(DETAIL_BENCH.id).uiState.value

            assertEquals(
                listOf("Unrack the bar.", "Lower it to the chest.", "Press back to lockout."),
                state.instructionSteps,
            )
        }

    @Test
    fun `an id that is not in the catalogue reads as missing, not as loading forever`() =
        runTest {
            val state = viewModel(NO_SUCH_ID).uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isMissing)
        }

    @Test
    fun `only a custom exercise may be rewritten`() =
        runTest {
            assertFalse(viewModel(DETAIL_BENCH.id).uiState.value.canEdit)
            assertTrue(viewModel(DETAIL_CUSTOM.id).uiState.value.canEdit)
        }

    @Test
    fun `editing the note opens it seeded with what is stored`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.NoteEditRequested)

            assertEquals(DETAIL_BENCH.notes, viewModel.uiState.value.notesDraft)
        }

    @Test
    fun `a saved note persists and closes the field`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.NoteEditRequested)
            viewModel.onEvent(ExerciseDetailEvent.NoteChanged("  Seat on 4. Elbows in.  "))
            viewModel.onEvent(ExerciseDetailEvent.NoteSaved)

            val stored = repository.getById(DETAIL_BENCH.id).first()
            assertEquals("Seat on 4. Elbows in.", stored?.notes)
            assertNull(viewModel.uiState.value.notesDraft)
        }

    @Test
    fun `a blank note clears the column rather than storing whitespace`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.NoteEditRequested)
            viewModel.onEvent(ExerciseDetailEvent.NoteChanged("   "))
            viewModel.onEvent(ExerciseDetailEvent.NoteSaved)

            assertNull(repository.getById(DETAIL_BENCH.id).first()?.notes)
        }

    @Test
    fun `a note the store refuses keeps the field open with the text in it`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)
            repository.updateFailure = IllegalStateException("disk full")

            viewModel.onEvent(ExerciseDetailEvent.NoteEditRequested)
            viewModel.onEvent(ExerciseDetailEvent.NoteChanged("Elbows in."))
            viewModel.onEvent(ExerciseDetailEvent.NoteSaved)

            val state = viewModel.uiState.value
            assertEquals("Elbows in.", state.notesDraft)
            assertFalse(state.isSavingNotes)
            assertEquals(ExerciseDetailMessage.NOTES_SAVE_FAILED, state.message)
        }

    @Test
    fun `cancelling the note leaves what is stored alone`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.NoteEditRequested)
            viewModel.onEvent(ExerciseDetailEvent.NoteChanged("Discarded."))
            viewModel.onEvent(ExerciseDetailEvent.NoteEditCancelled)

            assertNull(viewModel.uiState.value.notesDraft)
            assertEquals(DETAIL_BENCH.notes, repository.getById(DETAIL_BENCH.id).first()?.notes)
        }

    @Test
    fun `the edit form opens on what the exercise currently is`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)

            val draft = requireNotNull(viewModel.uiState.value.editDraft)
            assertEquals(DETAIL_CUSTOM.id, draft.id)
            assertEquals(DETAIL_CUSTOM.name, draft.name)
            assertEquals(EquipmentType.MACHINE, draft.equipment)
            assertEquals(LATS.id, draft.primaryMuscleGroupId)
            assertFalse(draft.isNew)
        }

    @Test
    fun `negative - a seeded exercise cannot be opened for editing`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)

            assertNull(viewModel.uiState.value.editDraft)
        }

    @Test
    fun `a saved edit rewrites the row and replaces its muscle links`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(
                ExerciseDetailEvent.EditChanged(
                    viewModel.uiState.value.editDraft!!.copy(
                        name = "Hammer incline press",
                        primaryMuscleGroupId = CHEST.id,
                        secondaryMuscleGroupIds = setOf(TRICEPS.id),
                    ),
                ),
            )
            viewModel.onEvent(ExerciseDetailEvent.EditSubmitted)

            val stored = repository.getById(DETAIL_CUSTOM.id).first()
            assertEquals("Hammer incline press", stored?.name)
            assertTrue(stored?.isCustom == true)

            val links = repository.getMuscleGroupLinks(DETAIL_CUSTOM.id).first()
            assertEquals(listOf(CHEST, TRICEPS), links.map { it.muscleGroup })
            assertEquals(listOf(true, false), links.map { it.isPrimary })
            assertNull(viewModel.uiState.value.editDraft)
            assertEquals(ExerciseDetailMessage.EXERCISE_UPDATED, viewModel.uiState.value.message)
        }

    @Test
    fun `an exercise is not a duplicate of itself`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(
                ExerciseDetailEvent.EditChanged(viewModel.uiState.value.editDraft!!.copy(notes = "Seat 2")),
            )

            val draft = viewModel.uiState.value.editDraft!!
            assertFalse(draft.isDuplicateName)
            assertTrue(draft.canSave)
        }

    @Test
    fun `a name another exercise already holds is flagged before the write`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(
                ExerciseDetailEvent.EditChanged(
                    viewModel.uiState.value.editDraft!!.copy(
                        name = DETAIL_BENCH.name,
                        equipment = EquipmentType.BARBELL,
                    ),
                ),
            )

            val draft = viewModel.uiState.value.editDraft!!
            assertTrue(draft.isDuplicateName)
            assertFalse(draft.canSave)
        }

    @Test
    fun `negative - a duplicate name is refused even when the draft says it is free`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(
                ExerciseDetailEvent.EditChanged(
                    viewModel.uiState.value.editDraft!!.copy(
                        name = DETAIL_BENCH.name,
                        equipment = EquipmentType.BARBELL,
                        isDuplicateName = false,
                    ),
                ),
            )
            viewModel.onEvent(ExerciseDetailEvent.EditSubmitted)

            assertEquals(DETAIL_CUSTOM.name, repository.getById(DETAIL_CUSTOM.id).first()?.name)
            assertTrue(viewModel.uiState.value.editDraft?.isDuplicateName == true)
        }

    @Test
    fun `an edit the store refuses keeps the form up and says so on it`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)
            repository.updateFailure = IllegalStateException("unique index")

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(
                ExerciseDetailEvent.EditChanged(viewModel.uiState.value.editDraft!!.copy(name = "Renamed")),
            )
            viewModel.onEvent(ExerciseDetailEvent.EditSubmitted)

            val draft = viewModel.uiState.value.editDraft
            assertEquals("Renamed", draft?.name)
            assertTrue(draft?.saveFailed == true)
            assertFalse(draft?.isSaving == true)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `negative - an incomplete draft is not written`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.EditRequested)
            viewModel.onEvent(ExerciseDetailEvent.EditChanged(ExerciseDraft(id = DETAIL_CUSTOM.id, name = "")))
            viewModel.onEvent(ExerciseDetailEvent.EditSubmitted)

            assertEquals(DETAIL_CUSTOM.name, repository.getById(DETAIL_CUSTOM.id).first()?.name)
        }

    @Test
    fun `the delete action confirms before it deletes anything`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.DeleteRequested)

            assertTrue(viewModel.uiState.value.confirmingDelete)
            assertNotNull(repository.getById(DETAIL_CUSTOM.id).first())
        }

    @Test
    fun `a confirmed delete removes the exercise and says the screen should leave`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)

            viewModel.onEvent(ExerciseDetailEvent.DeleteRequested)
            viewModel.onEvent(ExerciseDetailEvent.DeleteConfirmed)

            assertNull(repository.getById(DETAIL_CUSTOM.id).first())
            assertTrue(viewModel.uiState.value.isDeleted)
            assertFalse(viewModel.uiState.value.isMissing)
        }

    @Test
    fun `negative - a seeded exercise cannot be deleted`() =
        runTest {
            val viewModel = viewModel(DETAIL_BENCH.id)

            viewModel.onEvent(ExerciseDetailEvent.DeleteRequested)
            viewModel.onEvent(ExerciseDetailEvent.DeleteConfirmed)

            assertNotNull(repository.getById(DETAIL_BENCH.id).first())
            assertFalse(viewModel.uiState.value.isDeleted)
        }

    @Test
    fun `a delete the schema refuses closes the dialog and says so`() =
        runTest {
            val viewModel = viewModel(DETAIL_CUSTOM.id)
            repository.deleteFailure = IllegalStateException("foreign key")

            viewModel.onEvent(ExerciseDetailEvent.DeleteRequested)
            viewModel.onEvent(ExerciseDetailEvent.DeleteConfirmed)

            val state = viewModel.uiState.value
            assertFalse(state.isDeleted)
            assertFalse(state.confirmingDelete)
            assertEquals(ExerciseDetailMessage.DELETE_FAILED, state.message)
        }

    @Test
    fun `an exercise with history carries the engine's next target, read from all of it`() =
        runTest {
            history.setPerformances(DETAIL_BENCH.id, benchedLastTime())

            val target = viewModel(DETAIL_BENCH.id).uiState.value.nextTarget

            assertEquals(benchTarget(), target)
            assertEquals(listOf(null), history.requestedExclusions)
        }

    @Test
    fun `a workout in progress is left out of the target's history`() =
        runTest {
            sessions.setSessions(listOf(loggedSession(id = 7L, date = LocalDate.of(2026, 4, 28), isInProgress = true)))
            history.setPerformances(DETAIL_BENCH.id, benchedLastTime())

            viewModel(DETAIL_BENCH.id).uiState.value

            assertEquals(listOf(7L), history.requestedExclusions)
        }

    @Test
    fun `negative - an exercise never performed has no target`() =
        runTest {
            assertNull(viewModel(DETAIL_BENCH.id).uiState.value.nextTarget)
        }

    @Test
    fun `one record per kind reaches the screen, the newest of each`() =
        runTest {
            val records = FakePersonalRecordRepository(
                listOf(
                    benchRecord(id = 1, type = PrType.MAX_WEIGHT, weight = 80_000_000, at = 1_000),
                    benchRecord(id = 2, type = PrType.MAX_WEIGHT, weight = 92_000_000, at = 3_000),
                    benchRecord(id = 3, type = PrType.MAX_REPS, reps = 12, at = 2_000),
                ),
            )

            val state = viewModel(DETAIL_BENCH.id, records).uiState.value

            assertEquals(listOf(PrType.MAX_WEIGHT, PrType.MAX_REPS), state.records.map { it.type })
            assertEquals(92_000_000L, state.records.first().weight)
        }

    @Test
    fun `another exercise's records stay on that exercise`() =
        runTest {
            val records = FakePersonalRecordRepository(
                listOf(
                    benchRecord(id = 1, type = PrType.MAX_WEIGHT, weight = 92_000_000, at = 1_000)
                        .copy(exerciseId = DETAIL_CUSTOM.id),
                ),
            )

            assertTrue(viewModel(DETAIL_BENCH.id, records).uiState.value.records.isEmpty())
        }

    @Test
    fun `an exercise with no records carries none`() =
        runTest {
            assertTrue(viewModel(DETAIL_BENCH.id).uiState.value.records.isEmpty())
        }

    /** A record on the bench, dated. */
    private fun benchRecord(
        id: Long,
        type: PrType,
        at: Long,
        weight: Long? = null,
        reps: Int? = null,
    ) = PersonalRecord(
        id = id,
        exerciseId = DETAIL_BENCH.id,
        workoutSetId = id,
        type = type,
        weight = weight,
        reps = reps,
        achievedAt = at,
    )

    private companion object {
        /** Above every fixture's id. */
        const val NO_SUCH_ID = 9_999L
    }

    @Test
    fun `a note being typed comes back after process death`() =
        runTest {
            val handle = SavedStateHandle(mapOf("exerciseId" to DETAIL_BENCH.id, "addToSession" to false))
            val before = viewModel(DETAIL_BENCH.id, savedState = handle)
            before.onEvent(ExerciseDetailEvent.NoteEditRequested)
            before.onEvent(ExerciseDetailEvent.NoteChanged("Elbows tucked, pause on"))

            val state = viewModel(DETAIL_BENCH.id, savedState = handle.afterProcessDeath()).uiState.value

            assertEquals("Elbows tucked, pause on", state.notesDraft)
        }

    @Test
    fun `the edit form comes back with what was typed into it`() =
        runTest {
            val handle = SavedStateHandle(mapOf("exerciseId" to DETAIL_CUSTOM.id, "addToSession" to false))
            val before = viewModel(DETAIL_CUSTOM.id, savedState = handle)
            before.onEvent(ExerciseDetailEvent.EditRequested)
            before.onEvent(ExerciseDetailEvent.EditChanged(before.uiState.value.editDraft!!.copy(name = "Hammer pres")))

            val draft = viewModel(DETAIL_CUSTOM.id, savedState = handle.afterProcessDeath()).uiState.value.editDraft

            assertEquals("Hammer pres", draft?.name)
        }
}
