package com.titan.feature.history.template

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakeTemplateDraftRepository
import com.titan.core.domain.fake.FakeTemplateRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.draft
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.UpdateTemplateUseCase
import com.titan.core.domain.validation.SetValidator
import com.titan.core.testing.MainDispatcherRule
import com.titan.feature.history.afterProcessDeath
import com.titan.feature.history.navigation.NEW_TEMPLATE
import com.titan.feature.history.sessions.namedTemplate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The template editor's ViewModel against in-memory stores. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TemplateEditorViewModelTest {

    private val exercises = FakeExerciseRepository(exercises = listOf(BENCH, FLY, PUSHDOWN, PLANK, RUN, SWIM))
    private val drafts = FakeTemplateDraftRepository()
    private val preferences = FakeUserPreferencesRepository(
        UserPreferences(unitSystem = UnitSystem.METRIC, defaultRestDuration = 90.seconds),
    )

    private val deviceLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the plan is seeded from the stored template, in position order`() =
        runTest {
            val viewModel = viewModel()

            val state = viewModel.uiState.value
            assertEquals("Push Day", state.name)
            assertEquals(TemplateCategory.STRENGTH, state.category)
            assertEquals(
                listOf("Bench press", "Cable fly", "Tricep pushdown"),
                state.exercises.map { it.exercise?.name },
            )
            assertEquals(listOf(4, 3, 3), state.exercises.map { it.sets.size })
            assertEquals("80", state.exercises.first().sets.first().weight)
            assertFalse(state.isLoading)
            assertFalse(state.isDirty)
            assertFalse(state.canSave)
        }

    @Test
    fun `the superset the template was saved with is labelled and joined`() =
        runTest {
            val viewModel = viewModel()

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf(null, "A1", "A2"), rows.map { it.supersetLabel })
            assertEquals(listOf(false, true, false), rows.map { it.isLinkedToNext })
        }

    @Test
    fun `an id that resolves to nothing is a dead end rather than an empty editor`() =
        runTest {
            val viewModel = viewModel(templateId = 404)

            val state = viewModel.uiState.value
            assertTrue(state.isMissing)
            assertFalse(state.isLoading)
        }

    @Test
    fun `opening on no template at all is an empty editor asking for a name`() =
        runTest {
            val viewModel = viewModel(templateId = NEW_TEMPLATE)

            val state = viewModel.uiState.value
            assertTrue(state.isNew)
            assertFalse(state.isLoading)
            assertFalse(state.isMissing)
            assertEquals("", state.name)
            assertEquals(emptyList<TemplateExerciseRow>(), state.exercises)
            assertEquals(TemplateNamingDraft(name = ""), state.naming)
            assertFalse(state.isDirty)
        }

    @Test
    fun `a new template is inserted rather than rewriting anything`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templateId = NEW_TEMPLATE, templates = templates)

            viewModel.onEvent(TemplateEditorEvent.NameChanged("Pull Day · Back"))
            viewModel.onEvent(TemplateEditorEvent.CategoryChanged(TemplateCategory.HYPERTROPHY))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)
            viewModel.pick(listOf(FLY.id, PUSHDOWN.id))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertTrue(viewModel.uiState.value.isSaved)
            val written = templates.all.single { it.name == "Pull Day · Back" }
            assertEquals(TemplateCategory.HYPERTROPHY, written.category)
            assertEquals(
                listOf(FLY.id, PUSHDOWN.id),
                templates.storedExercises(written.id).map(TemplateExercise::exerciseId),
            )
            assertEquals(3, templates.storedExercises(1).size)
        }

    @Test
    fun `a second save of a new template that has landed does nothing`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templateId = NEW_TEMPLATE, templates = templates)

            viewModel.onEvent(TemplateEditorEvent.NameChanged("Pull Day · Back"))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)
            viewModel.pick(listOf(FLY.id))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertNull(viewModel.uiState.value.naming)
            assertEquals(1, templates.all.count { it.name == "Pull Day · Back" })
        }

    @Test
    fun `a save after the edits were discarded writes nothing`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.BackRequested)
            viewModel.onEvent(TemplateEditorEvent.DiscardConfirmed)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(4, templates.storedExercises(1).first().sets.size)
        }

    @Test
    fun `an editor that is closing after a save opens no dialog`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)
            assertTrue(viewModel.uiState.value.isSaved)
            viewModel.onEvent(TemplateEditorEvent.BackRequested)
            viewModel.onEvent(TemplateEditorEvent.NameEditRequested)

            assertFalse(viewModel.uiState.value.confirmingDiscard)
            assertNull(viewModel.uiState.value.naming)
        }

    @Test
    fun `a new template cannot be saved until it has both a name and an exercise`() =
        runTest {
            val viewModel = viewModel(templateId = NEW_TEMPLATE)

            viewModel.pick(listOf(FLY.id))
            assertTrue(viewModel.uiState.value.isDirty)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onEvent(TemplateEditorEvent.NameChanged("Pull Day"))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)
            assertTrue(viewModel.uiState.value.canSave)
        }

    @Test
    fun `a new template named after an existing one is refused in the dialog`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templateId = NEW_TEMPLATE, templates = templates)

            viewModel.onEvent(TemplateEditorEvent.NameChanged("Push Day"))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)
            viewModel.pick(listOf(FLY.id))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(true, viewModel.uiState.value.naming?.nameTaken)
            assertFalse(viewModel.uiState.value.isSaved)
            assertEquals(2, templates.all.size)
        }

    @Test
    fun `adding a set makes the draft dirty and reprices the estimate`() =
        runTest {
            val viewModel = viewModel()
            val before = viewModel.uiState.value.estimatedDuration

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))

            val state = viewModel.uiState.value
            assertEquals(5, state.exercises.first().sets.size)
            assertTrue(state.isDirty)
            assertTrue(state.canSave)
            assertTrue(state.estimatedDuration > before)
        }

    @Test
    fun `an added set copies the one above it rather than starting blank`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.SetTypeChanged(KEY_BENCH, viewModel.setKeyAt(0, 3), SetType.DROP_SET),
            )
            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))

            val added = viewModel.uiState.value.exercises.first().sets.last()
            assertEquals("80", added.weight)
            assertEquals("8", added.reps)
            assertEquals(SetType.DROP_SET, added.setType)
        }

    @Test
    fun `the first set of an exercise has nothing to copy and starts blank`() =
        runTest {
            val viewModel = viewModel()
            val bench = viewModel.setKeyAt(0, 0)
            repeat(4) {
                viewModel.onEvent(TemplateEditorEvent.SetRemoved(KEY_BENCH, viewModel.setKeyAt(0, 0)))
            }
            assertTrue(viewModel.uiState.value.exercises.first().sets.isEmpty())
            assertEquals(bench, bench)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))

            val added = viewModel.uiState.value.exercises.first().sets.single()
            assertEquals("", added.weight)
            assertEquals("", added.reps)
            assertEquals(SetType.NORMAL, added.setType)
        }

    @Test
    fun `removing a set leaves the others alone`() =
        runTest {
            val viewModel = viewModel()
            val second = viewModel.setKeyAt(0, 1)

            viewModel.onEvent(TemplateEditorEvent.SetRemoved(KEY_BENCH, second))

            val sets = viewModel.uiState.value.exercises.first().sets
            assertEquals(3, sets.size)
            assertFalse(sets.any { it.key == second })
            assertTrue(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `an exercise with every set removed is still a line of the plan`() =
        runTest {
            val viewModel = viewModel()

            repeat(4) {
                viewModel.onEvent(TemplateEditorEvent.SetRemoved(KEY_BENCH, viewModel.setKeyAt(0, 0)))
            }

            val state = viewModel.uiState.value
            assertEquals(3, state.exercises.size)
            assertTrue(state.exercises.first().sets.isEmpty())
            assertTrue(state.canSave)
        }

    @Test
    fun `each set carries its own type, so a plan can ramp and drop`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.SetTypeChanged(KEY_BENCH, viewModel.setKeyAt(0, 0), SetType.WARMUP),
            )
            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    KEY_BENCH,
                    viewModel.setKeyAt(0, 0),
                    TemplateSetField.WEIGHT,
                    "40",
                ),
            )
            viewModel.onEvent(
                TemplateEditorEvent.SetTypeChanged(KEY_BENCH, viewModel.setKeyAt(0, 3), SetType.DROP_SET),
            )

            val sets = viewModel.uiState.value.exercises.first().sets
            assertEquals(
                listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.DROP_SET),
                sets.map { it.setType },
            )
            assertEquals(listOf("40", "80", "80", "80"), sets.map { it.weight })
        }

    @Test
    fun `typing a figure back to what it was makes the draft clean again`() =
        runTest {
            val viewModel = viewModel()
            val first = viewModel.setKeyAt(0, 0)

            viewModel.onEvent(TemplateEditorEvent.SetFieldChanged(KEY_BENCH, first, TemplateSetField.REPS, "6"))
            viewModel.onEvent(TemplateEditorEvent.SetFieldChanged(KEY_BENCH, first, TemplateSetField.REPS, "8"))

            assertFalse(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `a figure that is not a number is refused on its own set and blocks the save`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    KEY_BENCH,
                    viewModel.setKeyAt(0, 1),
                    TemplateSetField.REPS,
                    "8x",
                ),
            )

            val state = viewModel.uiState.value
            assertEquals(
                listOf(emptySet(), setOf(TemplateSetField.REPS), emptySet(), emptySet()),
                state.exercises.first().sets.map { it.errors },
            )
            assertTrue(state.hasErrors)
            assertFalse(state.canSave)
        }

    @Test
    fun `a blank figure is the template declining to say, not an error`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(KEY_BENCH, viewModel.setKeyAt(0, 0), TemplateSetField.WEIGHT, ""),
            )

            val state = viewModel.uiState.value
            assertEquals(emptySet<TemplateSetField>(), state.exercises.first().sets.first().errors)
            assertTrue(state.canSave)
        }

    @Test
    fun `removing one member of a superset dissolves the pair`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_FLY))

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf("Bench press", "Tricep pushdown"), rows.map { it.exercise?.name })
            assertEquals(listOf(null, null), rows.map { it.supersetLabel })
        }

    @Test
    fun `dragging a member away from its partner tears the superset`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.ExercisesReordered(listOf(KEY_FLY, KEY_BENCH, KEY_PUSHDOWN)),
            )

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf("Cable fly", "Bench press", "Tricep pushdown"), rows.map { it.exercise?.name })
            assertEquals(listOf(null, null, null), rows.map { it.supersetLabel })
        }

    @Test
    fun `joining two neighbours makes them a superset, and tapping again breaks it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.SupersetLinked(KEY_BENCH))
            assertEquals(
                listOf("A1", "A2", "A3"),
                viewModel.uiState.value.exercises.map { it.supersetLabel },
            )

            viewModel.onEvent(TemplateEditorEvent.SupersetUnlinked(KEY_BENCH))
            assertEquals(
                listOf(null, "A1", "A2"),
                viewModel.uiState.value.exercises.map { it.supersetLabel },
            )
        }

    @Test
    fun `a join is resolved against the draft's own order, not the screen's`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                TemplateEditorEvent.ExercisesReordered(listOf(KEY_PUSHDOWN, KEY_BENCH, KEY_FLY)),
            )
            viewModel.onEvent(TemplateEditorEvent.SupersetLinked(KEY_BENCH))

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf("Tricep pushdown", "Bench press", "Cable fly"), rows.map { it.exercise?.name })
            assertEquals(listOf(null, "A1", "A2"), rows.map { it.supersetLabel })
        }

    @Test
    fun `a join under an exercise the plan no longer holds does nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.SupersetLinked(KEY_BENCH))

            assertEquals(
                listOf("A1", "A2"),
                viewModel.uiState.value.exercises.map { it.supersetLabel },
            )
        }

    @Test
    fun `picked exercises are appended with one blank set`() =
        runTest {
            val viewModel = viewModel(
                exercises = listOf(
                    TemplateExercise(id = KEY_BENCH, templateId = 1, exerciseId = BENCH.id, position = 0),
                ),
            )

            viewModel.pick(listOf(FLY.id))

            val rows = viewModel.uiState.value.exercises
            assertEquals(listOf("Bench press", "Cable fly"), rows.map { it.exercise?.name })
            val added = rows.last().sets.single()
            assertEquals("", added.weight)
            assertEquals("", added.reps)
            assertEquals(SetType.NORMAL, added.setType)
            assertTrue(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `an answer to a picker this editor never opened is refused`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExercisesPicked(listOf(FLY.id)))

            val state = viewModel.uiState.value
            assertEquals(3, state.exercises.size)
            assertFalse(state.isDirty)
            assertEquals(TemplateEditorMessage.EDITOR_RESTARTED, state.message)
        }

    @Test
    fun `an exercise no longer in the catalogue is left out and said out loud`() =
        runTest {
            val viewModel = viewModel()

            viewModel.pick(listOf(999))

            val state = viewModel.uiState.value
            assertEquals(3, state.exercises.size)
            assertEquals(TemplateEditorMessage.EXERCISES_UNAVAILABLE, state.message)
        }

    @Test
    fun `an exercise written from inside the picker is added rather than reported missing`() =
        runTest {
            val viewModel = viewModel()

            val landmine = exercises.insert(Exercise(name = "Landmine press"))
            viewModel.pick(listOf(landmine))

            val state = viewModel.uiState.value
            assertEquals(4, state.exercises.size)
            assertEquals("Landmine press", state.exercises.last().exercise?.name)
            assertNull(state.message)
        }

    @Test
    fun `a swap changes the movement and leaves the slot it sits in alone`() =
        runTest {
            val viewModel = viewModel()

            viewModel.swap(KEY_FLY, PUSHDOWN.id)

            val rows = viewModel.uiState.value.exercises
            assertEquals(
                listOf("Bench press", "Tricep pushdown", "Tricep pushdown"),
                rows.map { it.exercise?.name },
            )
            assertEquals("A1", rows[1].supersetLabel)
            assertTrue(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `the sets planned for a slot survive the movement in it changing`() =
        runTest {
            val viewModel = viewModel()

            val before = viewModel.uiState.value.exercises[1].sets

            viewModel.swap(KEY_FLY, PUSHDOWN.id)

            assertEquals(before, viewModel.uiState.value.exercises[1].sets)
        }

    @Test
    fun `a swap answered with an exercise that is gone changes nothing and says so`() =
        runTest {
            val viewModel = viewModel()

            viewModel.swap(KEY_FLY, 999)

            val state = viewModel.uiState.value
            assertEquals(TemplateEditorMessage.EXERCISE_UNAVAILABLE, state.message)
            assertEquals("Cable fly", state.exercises[1].exercise?.name)
            assertFalse(state.isDirty)
        }

    @Test
    fun `an add after a backed-out swap appends rather than filling the slot`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExerciseSwapRequested(KEY_FLY))
            viewModel.onEvent(TemplateEditorEvent.ExercisesPickClosed)
            viewModel.pick(listOf(PUSHDOWN.id))

            val rows = viewModel.uiState.value.exercises
            assertEquals(4, rows.size)
            assertEquals("Cable fly", rows[1].exercise?.name)
            assertEquals("Tricep pushdown", rows.last().exercise?.name)
        }

    @Test
    fun `an answer to a swap this editor never asked for is refused`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            val state = viewModel.uiState.value
            assertEquals("Cable fly", state.exercises[1].exercise?.name)
            assertFalse(state.isDirty)
            assertEquals(TemplateEditorMessage.EDITOR_RESTARTED, state.message)
        }

    @Test
    fun `the name dialog changes the draft and writes nothing`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.NameEditRequested)
            viewModel.onEvent(TemplateEditorEvent.NameChanged("Push Day · Heavy"))
            viewModel.onEvent(TemplateEditorEvent.CategoryChanged(TemplateCategory.HYPERTROPHY))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)

            val state = viewModel.uiState.value
            assertEquals("Push Day · Heavy", state.name)
            assertEquals(TemplateCategory.HYPERTROPHY, state.category)
            assertNull(state.naming)
            assertTrue(state.isDirty)
            assertEquals("Push Day", templates.all.single { it.id == 1L }.name)
        }

    @Test
    fun `cancelling the name dialog leaves the draft alone`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.NameEditRequested)
            viewModel.onEvent(TemplateEditorEvent.NameChanged("Something else"))
            viewModel.onEvent(TemplateEditorEvent.NameEditCancelled)

            assertEquals("Push Day", viewModel.uiState.value.name)
            assertFalse(viewModel.uiState.value.isDirty)
        }

    @Test
    fun `the name dialog cannot be opened or applied over a write in flight`() =
        runTest {
            val templates = templateStore()
            val gate = CompletableDeferred<Unit>()
            templates.writeGate = gate
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)
            assertTrue(viewModel.uiState.value.isSaving)

            viewModel.onEvent(TemplateEditorEvent.NameEditRequested)
            assertNull(viewModel.uiState.value.naming)

            gate.complete(Unit)
            assertEquals("Push Day", templates.all.single { it.id == 1L }.name)
            assertTrue(viewModel.uiState.value.isSaved)
        }

    @Test
    fun `saving writes the whole template and closes the screen`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_PUSHDOWN))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            val stored = templates.storedExercises(1)
            assertEquals(listOf(BENCH.id, FLY.id), stored.map(TemplateExercise::exerciseId))
            assertEquals(listOf(0, 1), stored.map(TemplateExercise::position))
            assertEquals(5, stored.first().sets.size)
            assertEquals(listOf(null, null), stored.map(TemplateExercise::supersetGroup))
            assertTrue(viewModel.uiState.value.isSaved)
        }

    @Test
    fun `saving a weight writes it back in milligrams, on the set it was typed into`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    KEY_BENCH,
                    viewModel.setKeyAt(0, 2),
                    TemplateSetField.WEIGHT,
                    "82.5",
                ),
            )
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(
                listOf(80_000_000L, 80_000_000L, 82_500_000L, 80_000_000L),
                templates.storedExercises(1).first().sets.map(PlannedSet::weight),
            )
        }

    @Test
    fun `saving writes the plan set for set, in the order it is drawn`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(
                TemplateEditorEvent.SetTypeChanged(KEY_BENCH, viewModel.setKeyAt(0, 0), SetType.WARMUP),
            )
            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    KEY_BENCH,
                    viewModel.setKeyAt(0, 0),
                    TemplateSetField.WEIGHT,
                    "40",
                ),
            )
            viewModel.onEvent(TemplateEditorEvent.SetRemoved(KEY_BENCH, viewModel.setKeyAt(0, 3)))
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(
                listOf(
                    PlannedSet(setType = SetType.WARMUP, reps = 8, weight = 40_000_000),
                    PlannedSet(reps = 8, weight = 80_000_000),
                    PlannedSet(reps = 8, weight = 80_000_000),
                ),
                templates.storedExercises(1).first().sets,
            )
        }

    @Test
    fun `a name already in use reopens the name dialog with the refusal on it`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.NameEditRequested)
            viewModel.onEvent(TemplateEditorEvent.NameChanged("Pull Day"))
            viewModel.onEvent(TemplateEditorEvent.NameConfirmed)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            val naming = viewModel.uiState.value.naming
            assertEquals("Pull Day", naming?.name)
            assertEquals(true, naming?.nameTaken)
            assertFalse(viewModel.uiState.value.isSaved)
            assertEquals("Push Day", templates.all.single { it.id == 1L }.name)
        }

    @Test
    fun `a template deleted underneath the editor becomes the dead end`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            templates.delete(1)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertTrue(viewModel.uiState.value.isMissing)
            assertFalse(viewModel.uiState.value.isSaved)
        }

    @Test
    fun `a store that cannot be written says so and keeps the draft`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            templates.writeFailure = IllegalStateException("disk full")
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            val state = viewModel.uiState.value
            assertEquals(TemplateEditorMessage.SAVE_FAILED, state.message)
            assertFalse(state.isSaved)
            assertEquals(5, state.exercises.first().sets.size)
        }

    @Test
    fun `a template edited down to nothing cannot be saved`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_FLY))
            viewModel.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_PUSHDOWN))

            val state = viewModel.uiState.value
            assertTrue(state.exercises.isEmpty())
            assertFalse(state.canSave)
        }

    @Test
    fun `backing out of an untouched editor leaves without asking`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(TemplateEditorEvent.BackRequested)

            assertFalse(viewModel.uiState.value.confirmingDiscard)
        }

    @Test
    fun `backing out with edits asks, and discarding leaves them unwritten`() =
        runTest {
            val templates = templateStore()
            val viewModel = viewModel(templates = templates)

            viewModel.onEvent(TemplateEditorEvent.SetAdded(KEY_BENCH))
            viewModel.onEvent(TemplateEditorEvent.BackRequested)
            assertTrue(viewModel.uiState.value.confirmingDiscard)

            viewModel.onEvent(TemplateEditorEvent.DiscardConfirmed)
            assertTrue(viewModel.uiState.value.isSaved)
            assertEquals(4, templates.storedExercises(1).first().sets.size)
        }

    @Test
    fun `a planned hold and run are seeded into the fields they are typed in`() =
        runTest {
            val viewModel = viewModel(exercises = timedBody())

            val (plank, run) = viewModel.uiState.value.exercises
            assertEquals(ExerciseType.ISOMETRIC, plank.exerciseType)
            assertEquals(listOf("0:45", "0:45", "0:45"), plank.sets.map(TemplateSetRow::duration))
            assertEquals("5", run.sets.single().distance)
            assertEquals("30:00", run.sets.single().duration)
            assertEquals(45.seconds * 3 + 30.seconds * 3 + 30.minutes, viewModel.uiState.value.estimatedDuration)
        }

    @Test
    fun `a planned time typed into the editor is saved as seconds`() =
        runTest {
            val templates = templateStore(timedBody())
            val viewModel = viewModel(templates = templates)
            val plank = viewModel.uiState.value.exercises.first()

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    plank.key,
                    plank.sets.first().key,
                    TemplateSetField.DURATION,
                    "1:00",
                ),
            )
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertTrue(viewModel.uiState.value.isSaved)
            val saved = templates.storedExercises(1)
            assertEquals(listOf(60L, 45L, 45L), saved.first().sets.map(PlannedSet::duration))
            assertEquals(PlannedSet(distance = 500_000, duration = 1_800), saved.last().sets.single())
        }

    @Test
    fun `negative - a planned time that is not a time is marked and blocks the save`() =
        runTest {
            val viewModel = viewModel(exercises = timedBody())
            val plank = viewModel.uiState.value.exercises.first()

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    plank.key,
                    plank.sets.first().key,
                    TemplateSetField.DURATION,
                    "1.5",
                ),
            )

            assertEquals(
                setOf(TemplateSetField.DURATION),
                viewModel.uiState.value.exercises.first().sets.first().errors,
            )
            assertFalse(viewModel.uiState.value.canSave)
        }

    @Test
    fun `a swap carries a planned distance across as the same distance`() =
        runTest {
            val templates = templateStore(timedBody())
            val viewModel = viewModel(templates = templates)

            viewModel.swap(KEY_FLY, SWIM.id)

            val swim = viewModel.uiState.value.exercises.last()
            assertEquals("5", swim.sets.single().distance)
            assertEquals("30:00", swim.sets.single().duration)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)
            assertEquals(
                PlannedSet(distance = 500_000, duration = 1_800),
                templates.storedExercises(1).last().sets.single(),
            )
        }

    @Test
    fun `a swap carries a bare planned time across as the time it was`() =
        runTest {
            val viewModel = viewModel(exercises = timedBody())
            val run = viewModel.uiState.value.exercises.last()

            viewModel.onEvent(
                TemplateEditorEvent.SetFieldChanged(run.key, run.sets.single().key, TemplateSetField.DURATION, "20"),
            )
            viewModel.swap(KEY_FLY, PLANK.id)

            assertEquals("20:00", viewModel.uiState.value.exercises.last().sets.single().duration)
        }

    /** `3 × 0:45` of a plank and a `5 km` run. */
    private fun timedBody() =
        listOf(
            TemplateExercise(
                id = KEY_BENCH,
                templateId = 1,
                exerciseId = PLANK.id,
                position = 0,
                sets = List(3) { PlannedSet(duration = 45) },
            ),
            TemplateExercise(
                id = KEY_FLY,
                templateId = 1,
                exerciseId = RUN.id,
                position = 1,
                sets = listOf(PlannedSet(distance = 500_000, duration = 1_800)),
            ),
        )

    /** A push day whose last two exercises are one superset, next to an unrelated template. */
    private fun templateStore(exercises: List<TemplateExercise> = pushDayBody()) =
        FakeTemplateRepository(
            templates = listOf(
                namedTemplate(1, "Push Day", TemplateCategory.STRENGTH),
                namedTemplate(2, "Pull Day"),
            ),
            exercises = exercises,
        )

    private fun pushDayBody() =
        listOf(
            TemplateExercise(
                id = KEY_BENCH,
                templateId = 1,
                exerciseId = BENCH.id,
                position = 0,
                sets = List(4) { PlannedSet(reps = 8, weight = 80_000_000) },
            ),
            TemplateExercise(
                id = KEY_FLY,
                templateId = 1,
                exerciseId = FLY.id,
                position = 1,
                supersetGroup = 0,
                sets = List(3) { PlannedSet(reps = 12) },
            ),
            TemplateExercise(
                id = KEY_PUSHDOWN,
                templateId = 1,
                exerciseId = PUSHDOWN.id,
                position = 2,
                supersetGroup = 0,
                sets = List(3) { PlannedSet(reps = 12) },
            ),
        )

    /** The key of one set of one exercise, read off the state. */
    private fun TemplateEditorViewModel.setKeyAt(
        exercise: Int,
        set: Int,
    ): Long = uiState.value.exercises[exercise].sets[set].key

    /** Types into one set's rep box, addressed the way the screen addresses it: by both keys. */
    private fun TemplateEditorViewModel.setReps(
        exercise: Int,
        set: Int,
        text: String,
    ) = onEvent(
        TemplateEditorEvent.SetFieldChanged(
            exerciseKey = uiState.value.exercises[exercise].key,
            setKey = setKeyAt(exercise, set),
            field = TemplateSetField.REPS,
            text = text,
        ),
    )

    @Test
    fun `a half-built new template comes back after the task itself is gone`() =
        runTest {
            val before = viewModel(templateId = NEW_TEMPLATE)
            before.name("Leg day")
            before.pick(listOf(BENCH.id, FLY.id))
            val setKey = before.setKeyAt(0, 0)
            before.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    exerciseKey = before.uiState.value.exercises.first().key,
                    setKey = setKey,
                    field = TemplateSetField.REPS,
                    text = "12",
                ),
            )

            val state = viewModel(templateId = NEW_TEMPLATE, savedState = newTemplateArguments()).uiState.value

            assertEquals("Leg day", state.name)
            assertEquals(listOf("Bench press", "Cable fly"), state.exercises.map { it.exercise?.name })
            assertEquals("12", state.exercises.first().sets.first().reps)
            assertTrue(state.canSave)
        }

    @Test
    fun `an edit to a stored template comes back, and is still measured against what is stored`() =
        runTest {
            val store = templateStore()
            val before = viewModel(templates = store)
            before.onEvent(TemplateEditorEvent.ExerciseRemoved(KEY_PUSHDOWN))

            val restored = viewModel(templates = store, savedState = SavedStateHandle(mapOf("templateId" to 1L)))

            val state = restored.uiState.value
            assertEquals(listOf("Bench press", "Cable fly"), state.exercises.map { it.exercise?.name })
            assertTrue(state.isDirty)
        }

    @Test
    fun `a restored draft goes on numbering new lines where it left off`() =
        runTest {
            val before = viewModel(templateId = NEW_TEMPLATE)
            before.pick(listOf(BENCH.id, FLY.id))

            val restored = viewModel(templateId = NEW_TEMPLATE, savedState = newTemplateArguments())
            restored.pick(listOf(PUSHDOWN.id))

            val keys = restored.uiState.value.exercises.map { it.key }
            assertEquals("two lines must never share a key: $keys", keys.size, keys.toSet().size)
            val setKeys = restored.uiState.value.exercises.flatMap { row -> row.sets.map { it.key } }
            assertEquals("two sets must never share a key: $setKeys", setKeys.size, setKeys.toSet().size)
        }

    @Test
    fun `a draft written in another unit system keeps the unit its figures were typed in`() =
        runTest {
            val before = viewModel(templateId = NEW_TEMPLATE)
            before.name("Leg day")
            before.pick(listOf(BENCH.id))
            before.onEvent(
                TemplateEditorEvent.SetFieldChanged(
                    exerciseKey = before.uiState.value.exercises.first().key,
                    setKey = before.setKeyAt(0, 0),
                    field = TemplateSetField.WEIGHT,
                    text = "100",
                ),
            )

            preferences.setUnitSystem(UnitSystem.IMPERIAL)
            val state = viewModel(templateId = NEW_TEMPLATE, savedState = newTemplateArguments()).uiState.value

            assertEquals(UnitSystem.METRIC, state.unitSystem)
            assertEquals("100", state.exercises.first().sets.first().weight)
        }

    @Test
    fun `the naming dialog comes back with what was typed into it`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to NEW_TEMPLATE))
            val before = viewModel(templateId = NEW_TEMPLATE, savedState = handle)
            before.onEvent(TemplateEditorEvent.NameChanged("Leg d"))
            before.onEvent(TemplateEditorEvent.CategoryChanged(TemplateCategory.HYPERTROPHY))

            val naming = viewModel(templateId = NEW_TEMPLATE, savedState = handle.afterProcessDeath())
                .uiState.value.naming

            assertEquals("Leg d", naming?.name)
            assertEquals(TemplateCategory.HYPERTROPHY, naming?.category)
        }

    @Test
    fun `a picker sent for before the process died still gets its answer`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to 1L))
            val before = viewModel(savedState = handle)
            before.onEvent(TemplateEditorEvent.ExercisesPickRequested)

            val restored = viewModel(savedState = handle.afterProcessDeath())
            restored.onEvent(TemplateEditorEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            val state = restored.uiState.value
            assertEquals(4, state.exercises.size)
            assertNull(state.message)
        }

    @Test
    fun `a swap sent for before the process died still lands in the slot it was asked for`() =
        runTest {
            val handle = SavedStateHandle(mapOf("templateId" to 1L))
            val before = viewModel(savedState = handle)
            before.onEvent(TemplateEditorEvent.ExerciseSwapRequested(KEY_BENCH))

            val restored = viewModel(savedState = handle.afterProcessDeath())
            restored.onEvent(TemplateEditorEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            val rows = restored.uiState.value.exercises
            assertEquals(3, rows.size)
            assertEquals("Tricep pushdown", rows.first().exercise?.name)
        }

    @Test
    fun `saving a template in pounds and miles leaves the figures it did not touch as they were`() =
        runTest {
            preferences.setUnitSystem(UnitSystem.IMPERIAL)
            val body = pushDayBody() + TemplateExercise(
                id = 99,
                templateId = 1,
                exerciseId = RUN.id,
                position = 3,
                sets = listOf(PlannedSet(distance = 500_000, duration = 1_800)),
            )
            val templates = templateStore(body)
            viewModel(templates = templates).setReps(exercise = 1, set = 0, text = "10")
            val restored = viewModel(templates = templates)

            restored.onEvent(TemplateEditorEvent.SaveRequested)

            val saved = templates.storedExercises(1)
            assertEquals(10, saved[1].sets.first().reps)
            assertEquals(body[0].sets, saved[0].sets)
            assertEquals(body[3].sets, saved[3].sets)
        }

    @Test
    fun `an untouched weight and distance at their limits can be saved in pounds and miles`() =
        runTest {
            preferences.setUnitSystem(UnitSystem.IMPERIAL)
            val heaviest = PlannedSet(
                weight = SetValidator.WEIGHT_MAX_MG,
                distance = SetValidator.DISTANCE_MAX_CM,
            )
            val body = pushDayBody().map { it.copy(sets = listOf(heaviest)) }
            val templates = templateStore(body)
            val viewModel = viewModel(templates = templates)

            viewModel.setReps(exercise = 0, set = 0, text = "9")
            assertTrue(viewModel.uiState.value.canSave)
            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(listOf(heaviest.copy(reps = 9)), templates.storedExercises(1).first().sets)
        }

    @Test
    fun `a draft restored after a language change keeps the figures it did not touch`() =
        runTest {
            Locale.setDefault(Locale.FRANCE)
            val plan = PlannedSet(weight = 60_123_456, reps = 8, distance = 512_345)
            val templates = templateStore(pushDayBody().map { it.copy(sets = listOf(plan)) })
            viewModel(templates = templates).setReps(exercise = 0, set = 0, text = "10")

            Locale.setDefault(Locale.US)
            val restored = viewModel(templates = templates)
            assertEquals("60,12", restored.uiState.value.exercises.first().sets.single().weight)
            restored.onEvent(TemplateEditorEvent.SaveRequested)

            assertEquals(listOf(plan.copy(reps = 10)), templates.storedExercises(1).first().sets)
        }

    @Test
    fun `a draft written without its stored figures takes them from the template`() =
        runTest {
            preferences.setUnitSystem(UnitSystem.IMPERIAL)
            val templates = templateStore()
            viewModel(templates = templates).setReps(exercise = 0, set = 0, text = "10")
            val figures = Regex(""","(stored|shown)(Weight|Distance)":[^,}]+""")
            val withoutFigures = checkNotNull(drafts.stored).replace(figures, "")
            assertFalse("stored" in withoutFigures || "shown" in withoutFigures)

            drafts.corrupt(withoutFigures)
            val reverted = viewModel(templates = templates)
            reverted.setReps(exercise = 0, set = 0, text = "8")
            assertFalse(reverted.uiState.value.isDirty)

            drafts.corrupt(withoutFigures)
            viewModel(templates = templates).onEvent(TemplateEditorEvent.SaveRequested)
            assertEquals(List(4) { 80_000_000L }, templates.storedExercises(1).first().sets.map(PlannedSet::weight))
        }

    @Test
    fun `a template that has been saved leaves no draft behind`() =
        runTest {
            val viewModel = viewModel(templateId = NEW_TEMPLATE)
            viewModel.name("Leg day")
            viewModel.pick(listOf(BENCH.id))
            assertNotNull("the draft should have been written as it was built", drafts.draft)

            viewModel.onEvent(TemplateEditorEvent.SaveRequested)

            assertNull(drafts.draft)
        }

    @Test
    fun `a discard the user confirmed leaves no draft behind`() =
        runTest {
            val viewModel = viewModel(templateId = NEW_TEMPLATE)
            viewModel.name("Leg day")
            viewModel.pick(listOf(BENCH.id))

            viewModel.onEvent(TemplateEditorEvent.BackRequested)
            viewModel.onEvent(TemplateEditorEvent.DiscardConfirmed)

            assertNull(drafts.draft)
        }

    @Test
    fun `a draft belonging to another template is not restored over this one`() =
        runTest {
            val before = viewModel(templateId = NEW_TEMPLATE)
            before.name("Leg day")

            val state = viewModel(templateId = 1, savedState = SavedStateHandle(mapOf("templateId" to 1L)))
                .uiState.value

            assertEquals("Push Day", state.name)
            assertFalse(state.isDirty)
        }

    @Test
    fun `a restored draft typed back to the stored plan is clean again`() =
        runTest {
            val store = templateStore()
            val before = viewModel(templates = store)
            before.setReps(exercise = 0, set = 0, text = "10")

            val restored = viewModel(templates = store, savedState = SavedStateHandle(mapOf("templateId" to 1L)))
            restored.setReps(exercise = 0, set = 0, text = "8")

            assertFalse(restored.uiState.value.isDirty)
            assertNull(drafts.draft)
        }

    @Test
    fun `an editor opened on another template leaves the draft where it is`() =
        runTest {
            val before = viewModel(templateId = NEW_TEMPLATE)
            before.name("Leg day")

            viewModel(savedState = SavedStateHandle(mapOf("templateId" to 1L)))

            assertEquals("Leg day", drafts.draft?.name)
        }

    @Test
    fun `a draft store that cannot be written does not take the editor down`() =
        runTest {
            drafts.saveFailure = IllegalStateException("the draft store is not writable")
            val viewModel = viewModel(templateId = NEW_TEMPLATE)

            viewModel.name("Leg day")
            viewModel.pick(listOf(BENCH.id))

            assertEquals("Leg day", viewModel.uiState.value.name)
            assertTrue(viewModel.uiState.value.canSave)
        }

    /** The ViewModel for one template, with its state already flowing. */
    private fun TestScope.viewModel(
        templateId: Long = 1,
        templates: FakeTemplateRepository = templateStore(),
        exercises: List<TemplateExercise>? = null,
        savedState: SavedStateHandle = SavedStateHandle(mapOf("templateId" to templateId)),
        drafts: FakeTemplateDraftRepository = this@TemplateEditorViewModelTest.drafts,
    ): TemplateEditorViewModel {
        val store = exercises?.let { templateStore(it) } ?: templates
        val viewModel = TemplateEditorViewModel(
            savedStateHandle = savedState,
            templateRepository = store,
            exerciseRepository = this@TemplateEditorViewModelTest.exercises,
            userPreferencesRepository = preferences,
            createTemplate = CreateTemplateUseCase(store),
            updateTemplate = UpdateTemplateUseCase(store),
            templateDrafts = drafts,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    /**
     * A pick, delivered the way the screen delivers one: the request that pushes the picker, then the answer that comes
     * back from it.
     */
    private fun TemplateEditorViewModel.pick(exerciseIds: List<Long>) {
        onEvent(TemplateEditorEvent.ExercisesPickRequested)
        onEvent(TemplateEditorEvent.ExercisesPicked(exerciseIds))
    }

    /** The ⇄ on one slot, then the picker's single answer. */
    private fun TemplateEditorViewModel.swap(
        key: Long,
        exerciseId: Long,
    ) {
        onEvent(TemplateEditorEvent.ExerciseSwapRequested(key))
        onEvent(TemplateEditorEvent.ExercisesPicked(listOf(exerciseId)))
    }

    /** The arguments a new editor is recreated with after the task record has gone. */
    private fun newTemplateArguments() = SavedStateHandle(mapOf("templateId" to NEW_TEMPLATE))

    /** Names the template the way the dialog does: type it, then confirm. */
    private fun TemplateEditorViewModel.name(name: String) {
        onEvent(TemplateEditorEvent.NameEditRequested)
        onEvent(TemplateEditorEvent.NameChanged(name))
        onEvent(TemplateEditorEvent.NameConfirmed)
    }

    private companion object {
        val BENCH = Exercise(id = 10, name = "Bench press")
        val FLY = Exercise(id = 11, name = "Cable fly")
        val PUSHDOWN = Exercise(id = 12, name = "Tricep pushdown")

        /** Rests 30 seconds of its own, which the estimate prices over the user's default. */
        val PLANK = Exercise(id = 13, name = "Plank", type = ExerciseType.ISOMETRIC, defaultRest = 30)
        val RUN = Exercise(id = 14, name = "Running, Outdoor", type = ExerciseType.ENDURANCE)
        val SWIM = Exercise(id = 15, name = "Swimming, Freestyle", type = ExerciseType.ENDURANCE)

        /** The stored `template_exercise` ids, which are the draft's keys. */
        const val KEY_BENCH = 100L
        const val KEY_FLY = 101L
        const val KEY_PUSHDOWN = 102L
    }
}
