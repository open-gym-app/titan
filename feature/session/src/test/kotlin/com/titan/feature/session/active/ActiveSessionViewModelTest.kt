package com.titan.feature.session.active

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeExerciseRepository
import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeNotificationPermission
import com.titan.core.domain.fake.FakeProgressionRepository
import com.titan.core.domain.fake.FakeRestSkipRequests
import com.titan.core.domain.fake.FakeSessionStateRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.fake.RecordingBackgroundRestTimer
import com.titan.core.domain.fake.RecordingIdleSessionMonitor
import com.titan.core.domain.fake.aSession
import com.titan.core.domain.fake.aSet
import com.titan.core.domain.model.ActiveExercise
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSet
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MechanicType
import com.titan.core.domain.model.PastPerformance
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.SuggestionReason
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.timer.RestTimerSnapshot
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.timer.StopwatchSnapshot
import com.titan.core.domain.usecase.AddPlannedSetsUseCase
import com.titan.core.domain.usecase.AddSessionExercisesUseCase
import com.titan.core.domain.usecase.DeleteSetUseCase
import com.titan.core.domain.usecase.DiscardSessionUseCase
import com.titan.core.domain.usecase.EditSetUseCase
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.LinkSupersetUseCase
import com.titan.core.domain.usecase.LogSetUseCase
import com.titan.core.domain.usecase.MarkSetCompletedUseCase
import com.titan.core.domain.usecase.NextLoadUseCase
import com.titan.core.domain.usecase.PauseSessionUseCase
import com.titan.core.domain.usecase.RemoveSessionExerciseUseCase
import com.titan.core.domain.usecase.RenameSessionUseCase
import com.titan.core.domain.usecase.ReorderSessionExercisesUseCase
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.domain.usecase.RestoreSetUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.SessionLifecycleLock
import com.titan.core.domain.usecase.SuggestWarmupUseCase
import com.titan.core.domain.usecase.SwapSessionExerciseUseCase
import com.titan.core.domain.usecase.UnlinkSupersetUseCase
import com.titan.core.domain.validation.SetValidator
import com.titan.core.testing.MainDispatcherRule
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.feature.session.SessionProgressionHandoff
import com.titan.feature.session.afterProcessDeath
import com.titan.feature.session.summary.FakeRecordStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What the workout screen does to the stores behind it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Suppress("LargeClass")
class ActiveSessionViewModelTest {

    private val clock = MutableClock(STARTED_AT)
    private val drafts = FakeInProgressSessionRepository()

    /** Where a finish leaves what it earned, for the recap to collect. */
    private val progressionHandoff = SessionProgressionHandoff()

    /** No records seeded: the mark-to-beat line is absent for an exercise with none. */
    private val personalRecords = FakeRecordStore()

    /** Ninety seconds of rest. */
    private val settings = FakeUserPreferencesRepository(UserPreferences(defaultRestDuration = 90.seconds))
    private val catalogue = FakeExerciseRepository(exercises = listOf(BENCH, INCLINE, FLY, PUSHDOWN))

    /** No history seeded: the target under the entry row is absent for an exercise with none. */
    private val history = FakeProgressionRepository()
    private val backgroundRest = RecordingBackgroundRestTimer()
    private val idleSession = RecordingIdleSessionMonitor()
    private val skipRequests = FakeRestSkipRequests()
    private val notificationPermission = FakeNotificationPermission()

    /** The clock `viewModelScope` runs on, held. */
    private val scheduler = TestCoroutineScheduler()

    private val deviceLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(deviceLocale)

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher(scheduler))

    @Test
    fun `logging a set writes it against the exercise being worked`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val logged = store.logged.single()
            assertEquals(1L, logged.sessionExerciseId)
            assertEquals(5, logged.reps)
            assertEquals(80_000_000L, logged.weight)
            assertTrue(logged.isCompleted)
        }

    @Test
    fun `the set carries its rating, its type and its note`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "40", reps = "12")
            viewModel.onEvent(ActiveSessionEvent.RpeChanged(BENCH_ROW, 75))
            viewModel.onEvent(ActiveSessionEvent.SetTypeChanged(BENCH_ROW, SetType.WARMUP))
            viewModel.onEvent(ActiveSessionEvent.NotesChanged(BENCH_ROW, "  left elbow  "))
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val logged = store.logged.single()
            assertEquals(75, logged.rpe)
            assertEquals(SetType.WARMUP, logged.setType)
            assertEquals("left elbow", logged.notes)
        }

    @Test
    fun `the figures move as soon as a set is logged`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(0, viewModel.uiState.value.stats?.totalSets)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(1, viewModel.uiState.value.stats?.totalSets)
            assertEquals(400_000_000L, viewModel.uiState.value.stats?.totalVolume)
        }

    @Test
    fun `a logged set clears the fields but keeps the set type`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.SetTypeChanged(BENCH_ROW, SetType.WARMUP))
            viewModel.enter(weight = "40", reps = "12")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val entry = viewModel.uiState.value.entryOf(BENCH_ROW)
            assertEquals("", entry.weight)
            assertEquals("", entry.reps)
            assertNull(entry.rpe)
            assertEquals(SetType.WARMUP, entry.setType)
        }

    @Test
    fun `the weight is read in the unit the user types in`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(
                store = store,
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
            )

            viewModel.enter(weight = "225", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(
                parseWeightMilligrams("225", UnitSystem.IMPERIAL),
                store.logged.single().weight,
            )
        }

    @Test
    fun `a superset's two writes are in flight at once without either logging twice`() =
        runTest {
            val store = pushDayStore()
            val incline = CompletableDeferred<Unit>()
            val fly = CompletableDeferred<Unit>()
            store.beforeInsert = { set ->
                when (set.sessionExerciseId) {
                    INCLINE_ROW -> incline.await()
                    FLY_ROW -> fly.await()
                    else -> Unit
                }
            }
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(INCLINE_ROW))
            viewModel.enter(weight = "20", reps = "15", sessionExerciseId = FLY_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(FLY_ROW))

            assertEquals(setOf(INCLINE_ROW, FLY_ROW), viewModel.uiState.value.loggingExerciseIds)

            incline.complete(Unit)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(FLY_ROW))
            fly.complete(Unit)

            assertEquals(1, store.logged.count { it.sessionExerciseId == FLY_ROW })
            assertEquals(1, store.logged.count { it.sessionExerciseId == INCLINE_ROW })
            assertTrue(viewModel.uiState.value.loggingExerciseIds.isEmpty())
        }

    @Test
    fun `a rep count outside the bounds is refused as it is typed`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "0")

            val error = viewModel.uiState.value.entryOf(BENCH_ROW).error
            assertTrue("expected a validator refusal, was $error", error is SetEntryError.Refused)
            assertFalse(viewModel.uiState.value.entryOf(BENCH_ROW).canLog)
        }

    @Test
    fun `the refusal is the validator's own wording`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "0")

            assertEquals(
                SetValidator.validate(
                    aSet(sessionExerciseId = 0, reps = 0, weight = 80_000_000L),
                ).reasonOrNull(),
                (viewModel.uiState.value.entryOf(BENCH_ROW).error as SetEntryError.Refused).reason,
            )
        }

    @Test
    fun `text that is not a number is told apart from a value out of bounds`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "heavy", reps = "5")

            assertEquals(SetEntryError.WeightNotANumber, viewModel.uiState.value.entryOf(BENCH_ROW).error)
        }

    @Test
    fun `an empty field is not an error`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "", reps = "")

            assertNull(viewModel.uiState.value.entryOf(BENCH_ROW).error)
            assertFalse(viewModel.uiState.value.entryOf(BENCH_ROW).canLog)
        }

    @Test
    fun `a refused set is never written`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "80", reps = "0")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(store.logged.isEmpty())
        }

    @Test
    fun `a plank logged as 1 30 stores ninety seconds and ticks the set`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.enterTimed(duration = "1:30")
            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).canLogEntry)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val logged = store.logged.single()
            assertEquals(90L, logged.duration)
            assertNull(logged.reps)
            assertTrue(logged.isCompleted)
        }

    @Test
    fun `a hold carries the weight added to it`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.onEvent(ActiveSessionEvent.WeightChanged(BENCH_ROW, "10"))
            viewModel.enterTimed(duration = "0:45")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(45L, store.logged.single().duration)
            assertEquals(10_000_000L, store.logged.single().weight)
        }

    @Test
    fun `a run of 5 km in 27 14 stores centimetres and seconds`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.enterTimed(distance = "5", duration = "27:14")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val logged = store.logged.single()
            assertEquals(500_000L, logged.distance)
            assertEquals(1_634L, logged.duration)
        }

    @Test
    fun `a run logged by time alone is accepted, as SetValidator allows`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.enterTimed(duration = "30:00")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(1_800L, store.logged.single().duration)
            assertNull(store.logged.single().distance)
        }

    @Test
    fun `a run with a distance and no time is not loggable yet, and is not an error either`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.enterTimed(distance = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(store.logged.isEmpty())
            assertFalse(viewModel.uiState.value.rowOf(BENCH_ROW).canLogEntry)
            assertNull(viewModel.uiState.value.entryOf(BENCH_ROW).error)
        }

    @Test
    fun `a swim is typed in kilometres like every other distance`() =
        runTest {
            val store = pushDayStore()
            val swim = BENCH.copy(name = "Swimming, Freestyle", type = ExerciseType.ENDURANCE)
            val viewModel = viewModel(store = store, catalogue = FakeExerciseRepository(exercises = listOf(swim)))

            viewModel.enterTimed(distance = "0.425", duration = "8:00")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(42_500L, store.logged.single().distance)
        }

    @Test
    fun `a bare number is seconds on a hold and minutes on a run`() =
        runTest {
            val holdStore = pushDayStore()
            val hold = viewModel(store = holdStore, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))
            hold.enterTimed(duration = "45")
            hold.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            val runStore = pushDayStore()
            val run = viewModel(store = runStore, catalogue = timedCatalogue(ExerciseType.ENDURANCE))
            run.enterTimed(duration = "30")
            run.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(45L, holdStore.logged.single().duration)
            assertEquals(1_800L, runStore.logged.single().duration)
        }

    @Test
    fun `negative - a time that is not a time is said under the row and never written`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.enterTimed(duration = "1.5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(SetEntryError.DurationNotATime, viewModel.uiState.value.entryOf(BENCH_ROW).error)
            assertTrue(store.logged.isEmpty())
        }

    @Test
    fun `negative - a distance that is not a number is said under the row`() =
        runTest {
            val viewModel = viewModel(catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.enterTimed(distance = "far", duration = "20:00")

            assertEquals(SetEntryError.DistanceNotANumber, viewModel.uiState.value.entryOf(BENCH_ROW).error)
            assertFalse(viewModel.uiState.value.rowOf(BENCH_ROW).canLogEntry)
        }

    @Test
    fun `a logged hold reads back as its time, and its previous set is a time too`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(timedSet(id = 1L, setNumber = 1, duration = 90L)),
            )
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            val row = viewModel.uiState.value.rowOf(BENCH_ROW)
            assertEquals("1:30", row.sets.single().entry.duration)
            assertTrue(row.sets.single().canComplete)
            assertNull(row.target)
        }

    @Test
    fun `a logged hold is corrected by typing a new time over it`() =
        runTest {
            val store = pushDayStore(sets = listOf(timedSet(id = 1L, setNumber = 1, duration = 90L)))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "1:45"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(105L, store.stored.single { it.id == 1L }.duration)
        }

    @Test
    fun `a planned hold that has no time yet cannot be ticked until one is typed`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(timedSet(id = 1L, setNumber = 1, duration = null, isCompleted = false)),
            )
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))
            assertFalse(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().canComplete)

            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "0:45"))

            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().canComplete)
        }

    @Test
    fun `the stopwatch fills the time field when it is stopped, and the tick still logs the set`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))
            advanceRestTo(47.seconds)
            assertEquals(BENCH_ROW, viewModel.uiState.value.timedExerciseId)
            assertEquals(47.seconds, viewModel.clocks.value.stopwatch)

            viewModel.onEvent(ActiveSessionEvent.StopwatchStopped(BENCH_ROW))

            assertNull(viewModel.uiState.value.timedExerciseId)
            assertNull(viewModel.clocks.value.stopwatch)
            assertEquals("0:47", viewModel.uiState.value.entryOf(BENCH_ROW).duration)
            assertTrue(store.logged.isEmpty())

            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            assertEquals(47L, store.logged.single().duration)
        }

    @Test
    fun `a second passing moves the clocks and leaves the screen state alone`() =
        runTest {
            val viewModel = viewModel(catalogue = timedCatalogue(ExerciseType.ISOMETRIC))
            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))
            val before = viewModel.uiState.value

            clock.advance(5_000)
            advanceRestTo(5.seconds)

            assertSame(before, viewModel.uiState.value)
            assertEquals(5.seconds, viewModel.clocks.value.stopwatch)
            assertEquals(5.seconds, viewModel.clocks.value.elapsed)
        }

    @Test
    fun `there is one stopwatch per workout`() =
        runTest {
            val both = FakeExerciseRepository(
                exercises = listOf(
                    BENCH.copy(type = ExerciseType.ISOMETRIC),
                    INCLINE.copy(type = ExerciseType.ISOMETRIC),
                ),
            )
            val viewModel = viewModel(catalogue = both)

            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(INCLINE_ROW))

            assertEquals(BENCH_ROW, viewModel.uiState.value.timedExerciseId)
            viewModel.onEvent(ActiveSessionEvent.StopwatchStopped(INCLINE_ROW))
            assertEquals(BENCH_ROW, viewModel.uiState.value.timedExerciseId)
        }

    @Test
    fun `the stopwatch is written into the draft the moment it starts`() =
        runTest {
            val viewModel = viewModel(catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))

            assertEquals(StopwatchSnapshot(BENCH_ROW, STARTED_AT), drafts.draft?.stopwatch)
        }

    @Test
    fun `the stopwatch survives a process death with its elapsed time intact`() =
        runTest {
            val catalogue = timedCatalogue(ExerciseType.ISOMETRIC)
            val before = viewModel(catalogue = catalogue)
            before.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))
            clock.advance(30_000)

            val restored = viewModel(catalogue = catalogue, drafts = FakeInProgressSessionRepository(drafts.draft))

            assertEquals(BENCH_ROW, restored.uiState.value.timedExerciseId)
            assertEquals(30.seconds, restored.clocks.value.stopwatch)
            restored.onEvent(ActiveSessionEvent.StopwatchStopped(BENCH_ROW))
            assertEquals("0:30", restored.uiState.value.entryOf(BENCH_ROW).duration)
        }

    @Test
    fun `a stopwatch on an exercise that has left the workout is not restored`() =
        runTest {
            val draft = ActiveSession(
                sessionId = ACTIVE_SESSION_ID,
                startedAt = STARTED_AT,
                stopwatch = StopwatchSnapshot(sessionExerciseId = 42L, startedAt = STARTED_AT),
            )

            val restored = viewModel(
                catalogue = timedCatalogue(ExerciseType.ISOMETRIC),
                drafts = FakeInProgressSessionRepository(draft),
            )

            assertNull(restored.uiState.value.timedExerciseId)
            assertNull(restored.clocks.value.stopwatch)
        }

    @Test
    fun `negative - a paused workout starts no stopwatch`() =
        runTest {
            val viewModel = viewModel(catalogue = timedCatalogue(ExerciseType.ISOMETRIC))
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            viewModel.onEvent(ActiveSessionEvent.StopwatchStarted(BENCH_ROW))

            assertNull(viewModel.uiState.value.timedExerciseId)
        }

    @Test
    fun `a half-typed time survives a process death through the draft`() =
        runTest {
            val catalogue = timedCatalogue(ExerciseType.ENDURANCE)
            val before = viewModel(catalogue = catalogue)
            before.enterTimed(distance = "5", duration = "27:14")

            val restored = viewModel(catalogue = catalogue, drafts = FakeInProgressSessionRepository(drafts.draft))

            val entry = restored.uiState.value.entryOf(BENCH_ROW)
            assertEquals("27:14", entry.duration)
            assertEquals("5", entry.distance)
        }

    @Test
    fun `the rest after a timed set says what the next set is in time`() =
        runTest {
            val viewModel = viewModel(catalogue = timedCatalogue(ExerciseType.ISOMETRIC))

            viewModel.enterTimed(duration = "1:30")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(90L, viewModel.uiState.value.restTarget?.duration)
        }

    @Test
    fun `a strength set with no rep count is not loggable, and is not an error either`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "80", reps = "")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(store.logged.isEmpty())
            assertFalse(viewModel.uiState.value.rowOf(BENCH_ROW).canLogEntry)
            assertNull(viewModel.uiState.value.entryOf(BENCH_ROW).error)
        }

    @Test
    fun `a planned set with nothing in it yet cannot be ticked off`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(id = 1, sessionExerciseId = BENCH_ROW, setNumber = 1, isCompleted = false)
                        .copy(reps = null, weight = null),
                ),
            )
            val viewModel = viewModel(store = store)

            assertFalse(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().canComplete)
        }

    @Test
    fun `typing the missing reps into a planned set arms its tick`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(id = 1, sessionExerciseId = BENCH_ROW, setNumber = 1, isCompleted = false)
                        .copy(reps = null),
                ),
            )
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1, text = "8"))

            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().canComplete)
        }

    @Test
    fun `a planned set the template did price can be ticked straight off`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(id = 1, sessionExerciseId = BENCH_ROW, setNumber = 1, isCompleted = false),
                ),
            )
            val viewModel = viewModel(store = store)

            val planned = viewModel.uiState.value.rowOf(BENCH_ROW).sets.single()
            assertTrue(planned.canComplete)
            assertFalse(planned.isCompleted)
            assertEquals("8", planned.entry.reps)
        }

    @Test
    fun `a logged row holds its stored values, in the fields`() =
        runTest {
            val viewModel = viewModel(store = benchStore())

            val second = viewModel.uiState.value.rowOf(BENCH_ROW).sets[1]
            assertEquals(2L, second.id)
            assertEquals("70", second.entry.weight)
            assertEquals("8", second.entry.reps)
        }

    @Test
    fun `a logged row reads out in the unit the user types in`() =
        runTest {
            val viewModel = viewModel(
                store = benchStore(),
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
            )

            assertEquals(
                formatWeightValue(60_000_000L, UnitSystem.IMPERIAL),
                viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight,
            )
        }

    @Test
    fun `every row is live at once, so two corrections can be half typed`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "62.5"))
            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 2L, text = "72.5"))

            val table = viewModel.uiState.value.rowOf(BENCH_ROW).sets
            assertEquals("62.5", table[0].entry.weight)
            assertEquals("72.5", table[1].entry.weight)
            assertEquals("and neither is written until it is left", emptyList<WorkoutSet>(), store.updated)
        }

    @Test
    fun `leaving a row writes what was typed over the set`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 2L, text = "72.5"))
            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 2L, text = "6"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 2L))

            val written = store.updated.single()
            assertEquals(2L, written.id)
            assertEquals(72_500_000L, written.weight)
            assertEquals(6, written.reps)
        }

    @Test
    fun `a rating picked off the menu is written on the spot`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRpeChanged(BENCH_ROW, setId = 2L, rpe = 95))

            assertEquals(95, store.updated.single().rpe)
        }

    private fun runStore(
        set: WorkoutSet = timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(distance = 500_000L),
    ) = pushDayStore(sets = listOf(set))

    @Test
    fun `the sheet opens on what the set stores and saves the climb and steps it is given`() =
        runTest {
            val store = runStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            assertEquals("", viewModel.uiState.value.cardioDetails?.elevation)

            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioStepsChanged("8400"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)

            val written = store.updated.single()
            assertEquals(12_000L, written.elevationGain)
            assertEquals(8_400, written.steps)
            assertEquals(500_000L, written.distance)
            assertEquals(1_800L, written.duration)
            assertNull(viewModel.uiState.value.cardioDetails)
        }

    @Test
    fun `a step count that is not a whole number keeps the sheet up and writes nothing`() =
        runTest {
            val store = runStore()
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioStepsChanged("8.4k"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)

            assertTrue(store.updated.isEmpty())
            assertEquals(SetEntryError.StepsNotANumber, viewModel.uiState.value.cardioDetails?.error)
        }

    @Test
    fun `dismissing the sheet keeps nothing it typed`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            assertEquals("50", viewModel.uiState.value.cardioDetails?.elevation)
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)

            assertTrue(store.updated.isEmpty())
            assertNull(viewModel.uiState.value.cardioDetails)
            assertEquals("50", viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.elevation)
        }

    @Test
    fun `a climb between two whole metres survives the sheet being opened and dismissed`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 12_009L))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            assertEquals("120", viewModel.uiState.value.cardioDetails?.elevation)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)

            assertTrue(store.updated.isEmpty())
        }

    @Test
    fun `dismissing the sheet before the read catches up keeps the climb just saved`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))
            val read = CompletableDeferred<Unit>()
            store.beforeSetsRead = { read.await() }

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)
            read.complete(Unit)

            assertEquals(12_000L, store.stored.single().elevationGain)
            assertEquals("120", viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.elevation)
        }

    @Test
    fun `dismissing the sheet while its last save is being written keeps the climb just saved`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)
            write.complete(Unit)

            assertEquals(12_000L, store.stored.single().elevationGain)
            assertEquals("120", viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.elevation)
        }

    @Test
    fun `a save queued behind another write does not store what the reopened sheet is typing`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }

            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "29:00"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            write.complete(Unit)
            assertEquals(12_000L, store.stored.single().elevationGain)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)

            assertEquals(12_000L, store.stored.single().elevationGain)
        }

    @Test
    fun `a recorded climb is on the row it belongs to, for the line under it`() =
        runTest {
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(steps = 8_400))
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))

            val entry = viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry
            assertTrue(entry.hasCardioDetails)
            assertEquals("8400", entry.steps)
        }

    @Test
    fun `a set type picked off the menu is written on the spot`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(
                ActiveSessionEvent.SetEditTypeChanged(BENCH_ROW, setId = 2L, setType = SetType.DROP_SET),
            )

            assertEquals(SetType.DROP_SET, store.updated.single().setType)
        }

    @Test
    fun `negative - leaving a row nobody typed into writes nothing`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 2L))

            assertEquals(emptyList<WorkoutSet>(), store.updated)
        }

    @Test
    fun `negative - a row typed back to what it said writes nothing`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 2L, text = "70.0"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 2L))

            assertEquals(emptyList<WorkoutSet>(), store.updated)
            assertEquals("70", viewModel.uiState.value.rowOf(BENCH_ROW).sets[1].entry.weight)
        }

    @Test
    fun `a correction keeps the note the set was logged with`() =
        runTest {
            val store = FakeActiveSessionStore(
                session = runningSession(),
                exercises = listOf(activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)),
                sets = listOf(
                    loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1).copy(notes = "left elbow"),
                ),
            )
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "62.5"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals("left elbow", store.updated.single().notes)
        }

    @Test
    fun `the figures move as soon as a correction is written`() =
        runTest {
            val viewModel = viewModel(store = benchStore())
            assertEquals(1_160_000_000L, viewModel.uiState.value.stats?.totalVolume)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "5"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(860_000_000L, viewModel.uiState.value.stats?.totalVolume)
            assertEquals(2, viewModel.uiState.value.stats?.totalSets)
        }

    @Test
    fun `correcting the reps in pounds leaves a weight logged in kilograms as it was`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(
                store = store,
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
            )

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            val written = store.updated.single()
            assertEquals(9, written.reps)
            assertEquals(60_000_000L, written.weight)
        }

    @Test
    fun `correcting the time in miles leaves a distance logged in kilometres as it was`() =
        runTest {
            val store = runStore()
            val viewModel = viewModel(
                store = store,
                catalogue = timedCatalogue(ExerciseType.ENDURANCE),
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
            )

            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "29:00"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(500_000L, store.updated.single().distance)
        }

    @Test
    fun `correcting the reps in pounds keeps the heaviest weight a set can hold`() =
        runTest {
            val heaviest = SetValidator.WEIGHT_MAX_MG
            val store = pushDayStore(
                sets = listOf(loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, weight = heaviest)),
            )
            val viewModel = viewModel(
                store = store,
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
            )

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            assertNull(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.error)
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(heaviest, store.updated.single().weight)
        }

    @Test
    fun `a correction taken back before the read catches up is written`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)
            val read = CompletableDeferred<Unit>()
            store.beforeSetsRead = { read.await() }

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "10"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            read.complete(Unit)

            assertEquals(10, store.stored.first { it.id == 1L }.reps)
            assertEquals("10", viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.reps)
        }

    @Test
    fun `a correction that breaks a bound is refused, and the row keeps what was typed`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "0"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            val refused = viewModel.uiState.value.rowOf(BENCH_ROW).sets[0]
            assertTrue(refused.entry.error is SetEntryError.Refused)
            assertEquals("0", refused.entry.reps)
            assertEquals("nothing is written", emptyList<WorkoutSet>(), store.updated)
        }

    @Test
    fun `a correction that is not a number is refused the same way it is on the entry row`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "eighty"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            val refused = viewModel.uiState.value.rowOf(BENCH_ROW).sets[0]
            assertEquals(SetEntryError.WeightNotANumber, refused.entry.error)
            assertEquals(emptyList<WorkoutSet>(), store.updated)
        }

    @Test
    fun `a row being written is inert until the write comes back`() =
        runTest {
            val store = benchStore()
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            write.complete(Unit)

            assertEquals(1, store.updated.size)
            assertTrue(
                "and the row says so while it is out",
                viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].isSaving.not(),
            )
        }

    @Test
    fun `a pick made while the row is being written is queued rather than dropped`() =
        runTest {
            val store = benchStore()
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRpeChanged(BENCH_ROW, setId = 1L, rpe = 80))
            viewModel.onEvent(
                ActiveSessionEvent.SetEditTypeChanged(BENCH_ROW, setId = 1L, setType = SetType.WARMUP),
            )
            write.complete(Unit)

            val stored = store.stored.first { it.id == 1L }
            assertEquals(80, stored.rpe)
            assertEquals(SetType.WARMUP, stored.setType)
        }

    @Test
    fun `a correction to one row leaves what is being typed into another alone`() =
        runTest {
            val store = benchStore()
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 2L, text = "72.5"))
            write.complete(Unit)

            assertEquals("72.5", viewModel.uiState.value.rowOf(BENCH_ROW).sets[1].entry.weight)
            assertEquals(9, store.updated.single().reps)
        }

    @Test
    fun `a correction refused for a reason the row cannot show is said in the bar`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            store.editFailure = IllegalStateException("disk full")
            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(ActiveSessionMessage.SET_EDIT_REJECTED, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.error)
            assertEquals("9", viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.reps)
        }

    @Test
    fun `switching units converts the rows and keeps the corrections typed over them`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val viewModel = viewModel(store = benchStore(), settings = settings)

            viewModel.onEvent(ActiveSessionEvent.SetEditRepsChanged(BENCH_ROW, setId = 1L, text = "9"))
            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals(
                formatWeightValue(60_000_000L, UnitSystem.IMPERIAL),
                viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight,
            )
            assertEquals("9", viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.reps)
        }

    @Test
    fun `a weight typed over a logged set and written after a switch of units is the weight that was typed`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = benchStore()
            val viewModel = viewModel(store = store, settings = settings)
            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "100"))

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals("220.46", viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight)
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(100_000_000L, store.updated.single().weight)
        }

    @Test
    fun `the climb sheet stays open over a switch of units, with the climb converted`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(distance = 500_000L))
            val viewModel = viewModel(
                store = store,
                settings = settings,
                catalogue = timedCatalogue(ExerciseType.ENDURANCE),
            )
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("100"))

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals("328", viewModel.uiState.value.cardioDetails?.elevation)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)

            assertEquals(10_000L, store.updated.single().elevationGain)
        }

    @Test
    fun `a set typed in kilograms and logged after a switch to pounds is the weight that was typed`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = pushDayStore()
            val viewModel = viewModel(store = store, settings = settings)
            viewModel.enter(weight = "100", reps = "5")

            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals(
                formatWeightValue(100_000_000L, UnitSystem.IMPERIAL),
                viewModel.uiState.value.rowOf(BENCH_ROW).entry.weight,
            )
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            assertEquals(100_000_000L, store.logged.single().weight)
        }

    @Test
    fun `a set typed in pounds reads as it was typed after a switch to kilograms and back`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val viewModel = viewModel(store = pushDayStore(), settings = settings)
            viewModel.enter(weight = "135", reps = "5")

            settings.setUnitSystem(UnitSystem.METRIC)
            assertEquals("61.23", viewModel.uiState.value.rowOf(BENCH_ROW).entry.weight)
            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals("135", viewModel.uiState.value.rowOf(BENCH_ROW).entry.weight)
        }

    @Test
    fun `a draft restored after a unit switch still holds the weight that was typed`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val drafts = FakeInProgressSessionRepository()
            val viewModel = viewModel(store = pushDayStore(), drafts = drafts, settings = settings)
            viewModel.enter(weight = "135", reps = "4")
            settings.setUnitSystem(UnitSystem.METRIC)
            viewModel.onEvent(ActiveSessionEvent.RepsChanged(BENCH_ROW, "5"))
            scheduler.advanceTimeBy(DRAFT_SETTLED)

            val restored = viewModel(
                store = pushDayStore(),
                drafts = FakeInProgressSessionRepository(drafts.draft),
                settings = settings,
            )
            assertEquals("61.23", restored.uiState.value.rowOf(BENCH_ROW).entry.weight)
            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals("135", restored.uiState.value.rowOf(BENCH_ROW).entry.weight)
        }

    @Test
    fun `a weight retyped after a unit switch is logged as retyped`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = pushDayStore()
            val viewModel = viewModel(store = store, settings = settings)
            viewModel.enter(weight = "100", reps = "5")

            settings.setUnitSystem(UnitSystem.IMPERIAL)
            settings.setUnitSystem(UnitSystem.METRIC)
            viewModel.enter(weight = "102.5", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(102_500_000L, store.logged.single().weight)
        }

    @Test
    fun `a correction still being written when the units change is not read back in the new unit`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = benchStore()
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }
            val viewModel = viewModel(store = store, settings = settings)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "100"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            write.complete(Unit)
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(100_000_000L, store.stored.first { it.id == 1L }.weight)
            assertEquals("one write, and it is the one the user made", 1, store.updated.size)
            assertEquals(
                formatWeightValue(100_000_000L, UnitSystem.IMPERIAL),
                viewModel.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight,
            )
        }

    @Test
    fun `a save queued behind another write when the units change stores the climb as it was typed`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(
                store = store,
                settings = settings,
                catalogue = timedCatalogue(ExerciseType.ENDURANCE),
            )
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }

            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "29:00"))
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            write.complete(Unit)

            assertEquals(12_000L, store.stored.single().elevationGain)
            assertEquals("2953", viewModel.uiState.value.cardioDetails?.elevation)
        }

    @Test
    fun `dismissing the sheet after the units change under a pending save keeps the climb just saved`() =
        runTest {
            val settings = FakeUserPreferencesRepository()
            val store = runStore(timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(elevationGain = 5_000L))
            val viewModel = viewModel(
                store = store,
                settings = settings,
                catalogue = timedCatalogue(ExerciseType.ENDURANCE),
            )
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }

            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("120"))
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsSaved)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsRequested(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.CardioElevationChanged("900"))
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            viewModel.onEvent(ActiveSessionEvent.CardioDetailsDismissed)
            write.complete(Unit)

            assertEquals(12_000L, store.stored.single().elevationGain)
            assertEquals("394", viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.elevation)
        }

    @Test
    fun `a paused workout takes no correction`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "62.5"))
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertFalse(viewModel.uiState.value.isEditable)
            assertEquals(emptyList<WorkoutSet>(), store.updated)
            assertEquals(ActiveSessionMessage.SET_EDIT_REJECTED, viewModel.uiState.value.message)
        }

    @Test
    fun `deleting a set takes it out and closes the numbers up`() =
        runTest {
            val store = threeSetStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 2L, text = "72.5"))
            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))

            val table = viewModel.uiState.value.rowOf(BENCH_ROW).sets
            assertEquals(listOf(1L, 3L), table.map(LoggedSet::id))
            assertEquals(listOf(1, 2), store.stored.map(WorkoutSet::setNumber))
            assertEquals("75", table[1].entry.weight)
        }

    @Test
    fun `the figures move as soon as a set is deleted`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())
            assertEquals(3, viewModel.uiState.value.stats?.totalSets)

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 3L))

            assertEquals(2, viewModel.uiState.value.stats?.totalSets)
            assertEquals(1_160_000_000L, viewModel.uiState.value.stats?.totalVolume)
        }

    @Test
    fun `undoing puts the set back where it was`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))
            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)

            val table = viewModel.uiState.value.rowOf(BENCH_ROW).sets
            assertEquals(
                "back in the place it had, with the values it was logged with",
                listOf("60", "70", "75"),
                table.map { it.entry.weight },
            )
            assertEquals(3, viewModel.uiState.value.stats?.totalSets)
        }

    @Test
    fun `the offer to undo is consumed by taking it`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))
            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)
            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)

            assertNull(viewModel.uiState.value.deletedSet)
            assertEquals(3, viewModel.uiState.value.rowOf(BENCH_ROW).sets.size)
        }

    @Test
    fun `an offer that lapses leaves the workout as it is`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))
            viewModel.onEvent(ActiveSessionEvent.SetDeleteDismissed)

            assertNull(viewModel.uiState.value.deletedSet)
            assertEquals(2, viewModel.uiState.value.rowOf(BENCH_ROW).sets.size)
        }

    @Test
    fun `a delete the store refuses says so and leaves the set alone`() =
        runTest {
            val store = threeSetStore()
            val viewModel = viewModel(store = store)

            store.editFailure = IllegalStateException("disk full")
            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))

            assertEquals(ActiveSessionMessage.DELETE_SET_FAILED, viewModel.uiState.value.message)
            assertNull("nothing is offered back, because nothing went", viewModel.uiState.value.deletedSet)
            assertEquals(3, viewModel.uiState.value.rowOf(BENCH_ROW).sets.size)
        }

    @Test
    fun `a delete the store half performs still offers the set back`() =
        runTest {
            val store = threeSetStore()
            val viewModel = viewModel(store = store)

            store.renumberFailure = IllegalStateException("disk full")
            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))

            val offered = requireNotNull(viewModel.uiState.value.deletedSet)
            assertEquals(2L, offered.id)
            assertEquals("the number it had is what puts it back", 2, offered.setNumber)
            assertNull(viewModel.uiState.value.message)
            assertEquals(
                listOf(1L, 3L),
                viewModel.uiState.value.rowOf(BENCH_ROW).sets.map(LoggedSet::id),
            )
        }

    @Test
    fun `a restore the store half performs says where the set went`() =
        runTest {
            val store = threeSetStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))
            store.renumberFailure = IllegalStateException("disk full")
            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)

            assertEquals(ActiveSessionMessage.SET_RESTORED_AT_END, viewModel.uiState.value.message)
            assertEquals(3, viewModel.uiState.value.rowOf(BENCH_ROW).sets.size)
        }

    @Test
    fun `an undo over a workout that has ended is withdrawn rather than ignored`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 2L))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)

            assertNull(viewModel.uiState.value.deletedSet)
        }

    @Test
    fun `an undo taken over a deletion still in flight waits for it`() =
        runTest {
            val store = threeSetStore()
            val write = CompletableDeferred<Unit>()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 3L))
            store.beforeDelete = { write.await() }
            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 1L))
            viewModel.onEvent(ActiveSessionEvent.SetDeleteUndone)
            write.complete(Unit)

            assertEquals(
                "the restored set is back on the end, and the table reads 1, 2",
                listOf(1 to "70", 2 to "75"),
                store.stored.sortedBy(WorkoutSet::setNumber).map { it.setNumber to it.weightText() },
            )
        }

    @Test
    fun `deleting one set leaves a correction being typed into another alone`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 3L, text = "77.5"))
            viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId = 1L))

            val table = viewModel.uiState.value.rowOf(BENCH_ROW).sets
            assertEquals(listOf(2L, 3L), table.map(LoggedSet::id))
            assertEquals("77.5", table.single { it.id == 3L }.entry.weight)
        }

    @Test
    fun `un-ticking a set leaves it in the table and takes it out of the figures`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = false),
            )

            val table = viewModel.uiState.value.rowOf(BENCH_ROW).sets
            assertEquals("this is not a deletion", listOf(1L, 2L, 3L), table.map(LoggedSet::id))
            assertFalse(table.single { it.id == 2L }.isCompleted)
            assertEquals(2, viewModel.uiState.value.stats?.totalSets)
        }

    @Test
    fun `the tick goes back on the same way it came off`() =
        runTest {
            val viewModel = viewModel(store = threeSetStore())

            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = false),
            )
            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = true),
            )

            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single { it.id == 2L }.isCompleted)
            assertEquals(3, viewModel.uiState.value.stats?.totalSets)
        }

    @Test
    fun `an un-ticked set is not mistaken for the row being typed when the draft comes back`() =
        runTest {
            val draft = ActiveSession(
                sessionId = ACTIVE_SESSION_ID,
                startedAt = STARTED_AT,
                exercises = listOf(
                    ActiveExercise(
                        exerciseId = BENCH.id,
                        sessionExerciseId = BENCH_ROW,
                        sets = listOf(
                            ActiveSet(id = 1L, reps = 10, weight = 60_000_000L, isCompleted = true, completedAt = 1L),
                            ActiveSet(id = 2L, reps = 8, weight = 70_000_000L, isCompleted = false),
                        ),
                    ),
                ),
            )

            val restored = viewModel(store = threeSetStore(), drafts = FakeInProgressSessionRepository(draft))

            assertEquals(SetEntry(), restored.uiState.value.entryOf(BENCH_ROW))
        }

    @Test
    fun `a tick the store refuses says so and leaves the set as it was`() =
        runTest {
            val store = threeSetStore()
            val viewModel = viewModel(store = store)
            store.editFailure = IllegalStateException("disk full")

            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = false),
            )

            assertEquals(ActiveSessionMessage.SET_COMPLETION_FAILED, viewModel.uiState.value.message)
            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).sets.single { it.id == 2L }.isCompleted)
        }

    @Test
    fun `an exercise emptied by deleting its sets can then be removed`() =
        runTest {
            val store = benchStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.ExerciseRemoved(BENCH_ROW))
            assertEquals(ActiveSessionMessage.EXERCISE_HAS_SETS, viewModel.uiState.value.message)

            listOf(1L, 2L).forEach { setId ->
                viewModel.onEvent(ActiveSessionEvent.SetDeleted(BENCH_ROW, setId))
            }
            viewModel.onEvent(ActiveSessionEvent.ExerciseRemoved(BENCH_ROW))

            assertTrue(viewModel.uiState.value.exercises.none { it.sessionExerciseId == BENCH_ROW })
        }

    @Test
    fun `every exercise of the workout is on the screen, in the order it is performed`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(listOf(BENCH, INCLINE, FLY), state.exercises.map { it.exercise })
        }

    @Test
    fun `each exercise carries the sets logged against it`() =
        runTest {
            val viewModel = viewModel(
                store = pushDayStore(
                    sets = listOf(
                        loggedSet(id = 1, sessionExerciseId = 1, setNumber = 1),
                        loggedSet(id = 2, sessionExerciseId = 3, setNumber = 1),
                    ),
                ),
            )

            val state = viewModel.uiState.value
            assertEquals(1, state.rowOf(BENCH_ROW).setCount)
            assertEquals(0, state.rowOf(INCLINE_ROW).setCount)
            assertEquals(1, state.rowOf(FLY_ROW).setCount)
        }

    @Test
    fun `each exercise keeps its own half-typed set`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5", sessionExerciseId = BENCH_ROW)
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)

            val state = viewModel.uiState.value
            assertEquals("80", state.entryOf(BENCH_ROW).weight)
            assertEquals("30", state.entryOf(INCLINE_ROW).weight)
            assertEquals(SetEntry(), state.entryOf(FLY_ROW))
        }

    @Test
    fun `logging one exercise's set leaves the others' rows alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5", sessionExerciseId = BENCH_ROW)
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)

            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(SetEntry(), viewModel.uiState.value.entryOf(BENCH_ROW))
            assertEquals("30", viewModel.uiState.value.entryOf(INCLINE_ROW).weight)
        }

    @Test
    fun `the join between two members of a superset is drawn as joined`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())

            assertEquals(
                listOf(false, true, false),
                viewModel.uiState.value.exercises.map { it.isLinkedToNext },
            )
        }

    @Test
    fun `progress counts the exercises with something logged against them`() =
        runTest {
            val viewModel = viewModel(
                store = pushDayStore(sets = listOf(loggedSet(id = 1, sessionExerciseId = 1, setNumber = 1))),
            )

            assertEquals(1, viewModel.uiState.value.header?.progress?.completed)
            assertEquals(3, viewModel.uiState.value.header?.progress?.total)
        }

    @Test
    fun `progress and the recap agree about a set that is logged but not performed`() =
        runTest {
            val viewModel = viewModel(
                store = pushDayStore(
                    sets = listOf(
                        loggedSet(id = 1, sessionExerciseId = BENCH_ROW, setNumber = 1),
                        loggedSet(
                            id = 2,
                            sessionExerciseId = INCLINE_ROW,
                            setNumber = 1,
                            isCompleted = false,
                        ),
                    ),
                ),
            )
            val state = viewModel.uiState.value

            assertEquals(1, state.header?.progress?.completed)
            assertEquals(1, state.stats?.totalSets)
            assertEquals(1, state.rowOf(INCLINE_ROW).setCount)
            assertEquals(0, state.rowOf(INCLINE_ROW).completedSetCount)
        }

    @Test
    fun `a superset's group is carried on the row rather than sliced out of its label`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())
            val state = viewModel.uiState.value

            assertEquals(listOf(null, "A1", "A2"), state.exercises.map { it.supersetLabel })
            assertEquals(listOf(null, "A", "A"), state.exercises.map { it.supersetGroupName })
        }

    @Test
    fun `linking an exercise to the next one makes them a superset`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.SupersetLinked(INCLINE_ROW))

            val state = viewModel.uiState.value
            assertEquals(listOf(null, "A1", "A2"), state.exercises.map { it.supersetLabel })
            assertEquals(listOf(false, true, false), state.exercises.map { it.isLinkedToNext })
        }

    @Test
    fun `unlinking breaks the one join it was tapped on`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.SupersetLinked(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.SupersetLinked(INCLINE_ROW))

            viewModel.onEvent(ActiveSessionEvent.SupersetUnlinked(INCLINE_ROW))

            assertEquals(
                listOf("A1", "A2", null),
                viewModel.uiState.value.exercises.map { it.supersetLabel },
            )
        }

    @Test
    fun `a superset that cannot be formed is reported and changes nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.SupersetLinked(FLY_ROW))

            assertEquals(ActiveSessionMessage.SUPERSET_FAILED, viewModel.uiState.value.message)
            assertTrue(viewModel.uiState.value.exercises.all { it.supersetLabel == null })
        }

    @Test
    fun `exercises picked from the library are appended to the workout`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            assertEquals(
                listOf(BENCH, INCLINE, FLY, PUSHDOWN),
                viewModel.uiState.value.exercises.map { it.exercise },
            )
        }

    @Test
    fun `the same exercise can be added twice, because a workout may hold it twice`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(listOf(BENCH.id)))

            assertEquals(
                listOf(BENCH, INCLINE, FLY, BENCH),
                viewModel.uiState.value.exercises.map { it.exercise },
            )
        }

    @Test
    fun `an empty pick changes nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(emptyList()))

            assertEquals(3, viewModel.uiState.value.exercises.size)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `an exercise with nothing logged against it can be cut`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExerciseRemoved(FLY_ROW))

            assertEquals(listOf(BENCH, INCLINE), viewModel.uiState.value.exercises.map { it.exercise })
        }

    @Test
    fun `cutting an exercise takes its half-typed row with it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)

            viewModel.onEvent(ActiveSessionEvent.ExerciseRemoved(INCLINE_ROW))

            assertTrue(drafts.draft?.exercises.orEmpty().all { exercise -> exercise.sets.isEmpty() })
        }

    @Test
    fun `an exercise with a logged set is refused, and the refusal names the way past it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.ExerciseRemoved(BENCH_ROW))

            assertEquals(ActiveSessionMessage.EXERCISE_HAS_SETS, viewModel.uiState.value.message)
            assertEquals(BENCH, viewModel.uiState.value.exercises.first().exercise)
        }

    @Test
    fun `a reorder is written, and the workout comes back in the new order`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(
                ActiveSessionEvent.ExercisesReordered(listOf(FLY_ROW, BENCH_ROW, INCLINE_ROW)),
            )

            assertEquals(
                listOf(FLY, BENCH, INCLINE),
                viewModel.uiState.value.exercises.map { it.exercise },
            )
            assertEquals(listOf(0, 1, 2), viewModel.uiState.value.exercises.map { it.position })
            assertEquals(0, viewModel.uiState.value.refusedReorders)
        }

    @Test
    fun `an order that is not this session's exercises is refused and changes nothing`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExercisesReordered(listOf(FLY_ROW, BENCH_ROW)))

            assertEquals(ActiveSessionMessage.REORDER_FAILED, viewModel.uiState.value.message)
            assertEquals(
                listOf(BENCH, INCLINE, FLY),
                viewModel.uiState.value.exercises.map { it.exercise },
            )
            assertEquals(1, viewModel.uiState.value.refusedReorders)
        }

    @Test
    fun `each refusal counts, so two in a row are two`() =
        runTest {
            val viewModel = viewModel()

            repeat(2) {
                viewModel.onEvent(ActiveSessionEvent.ExercisesReordered(listOf(FLY_ROW, BENCH_ROW)))
            }

            assertEquals(2, viewModel.uiState.value.refusedReorders)
        }

    @Test
    fun `the progress marks travel with the exercises they are about`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            assertEquals(
                listOf(true, false, false),
                viewModel.uiState.value.header?.progress?.exercises,
            )

            viewModel.onEvent(
                ActiveSessionEvent.ExercisesReordered(listOf(INCLINE_ROW, FLY_ROW, BENCH_ROW)),
            )

            val after = viewModel.uiState.value.header?.progress
            assertEquals(listOf(false, false, true), after?.exercises)
            assertEquals(1, after?.completed)
            assertEquals(3, after?.total)
        }

    @Test
    fun `a swapped slot holds the new exercise and keeps its place`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExerciseSwapped(INCLINE_ROW, PUSHDOWN.id))

            val state = viewModel.uiState.value
            assertEquals(listOf(BENCH, PUSHDOWN, FLY), state.exercises.map { it.exercise })
            assertEquals(1, state.rowOf(INCLINE_ROW).position)
        }

    @Test
    fun `a swap clears what was typed into that slot, and nothing else`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)
            viewModel.enter(weight = "80", reps = "5", sessionExerciseId = BENCH_ROW)

            viewModel.onEvent(ActiveSessionEvent.ExerciseSwapped(INCLINE_ROW, PUSHDOWN.id))

            assertEquals(SetEntry(), viewModel.uiState.value.entryOf(INCLINE_ROW))
            assertEquals("80", viewModel.uiState.value.entryOf(BENCH_ROW).weight)
        }

    @Test
    fun `a slot with a logged set is refused, and the refusal names the way past it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.ExerciseSwapped(BENCH_ROW, PUSHDOWN.id))

            assertEquals(ActiveSessionMessage.SWAP_HAS_SETS, viewModel.uiState.value.message)
            assertEquals(BENCH, viewModel.uiState.value.rowOf(BENCH_ROW).exercise)
        }

    @Test
    fun `asking for the picker changes nothing on its own`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ExerciseSwapRequested(INCLINE_ROW))

            assertEquals(
                listOf(BENCH, INCLINE, FLY),
                viewModel.uiState.value.exercises.map { it.exercise },
            )
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `the rename dialog opens on the name the session already has`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)

            assertEquals("Push day · Upper", viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `a session started without a name opens the dialog empty`() =
        runTest {
            val viewModel = viewModel(
                store = FakeActiveSessionStore(
                    session = runningSession(name = null),
                    exercises = listOf(activeExercise(id = 1, exerciseId = BENCH.id, position = 0)),
                ),
            )

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)

            assertEquals("", viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `renaming writes the name and closes the dialog`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)
            viewModel.onEvent(ActiveSessionEvent.NameChanged("Leg day"))
            viewModel.onEvent(ActiveSessionEvent.NameConfirmed)

            assertEquals("Leg day", viewModel.uiState.value.header?.name)
            assertNull(viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `clearing the field takes the session back to unnamed`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)
            viewModel.onEvent(ActiveSessionEvent.NameChanged("   "))
            viewModel.onEvent(ActiveSessionEvent.NameConfirmed)

            assertNull(viewModel.uiState.value.header?.name)
        }

    @Test
    fun `cancelling the dialog leaves the name alone`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)
            viewModel.onEvent(ActiveSessionEvent.NameChanged("Leg day"))
            viewModel.onEvent(ActiveSessionEvent.NameEditCancelled)

            assertNull(viewModel.uiState.value.nameDraft)
            assertEquals("Push day · Upper", viewModel.uiState.value.header?.name)
        }

    @Test
    fun `the elapsed clock counts from the session's own start`() =
        runTest {
            clock.advance(23.minutes.inWholeMilliseconds + 14.seconds.inWholeMilliseconds)

            assertEquals(23.minutes + 14.seconds, viewModel().clocks.value.elapsed)
        }

    @Test
    fun `pausing suspends the session and stops the clock`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(1.minutes.inWholeMilliseconds)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(10.minutes.inWholeMilliseconds)

            assertTrue(viewModel.uiState.value.isPaused)
            assertEquals(1.minutes, viewModel.clocks.value.elapsed)
        }

    @Test
    fun `resuming banks the pause rather than jumping the clock forward`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(1.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(10.minutes.inWholeMilliseconds)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            assertFalse(viewModel.uiState.value.isPaused)
            assertEquals(1.minutes, viewModel.clocks.value.elapsed)
        }

    @Test
    fun `a clock set back during a pause leaves the draft running, no time owed and none lost`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(10.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(-5.minutes.inWholeMilliseconds)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            assertEquals(false, drafts.draft?.isPaused)
            assertEquals(Duration.ZERO, drafts.draft?.pausedDuration)
            assertEquals(5.minutes, drafts.draft?.clockSetBack)
            assertEquals(10.minutes, viewModel.clocks.value.elapsed)

            val restored = viewModel(
                state = FakeSessionStateRepository(),
                drafts = FakeInProgressSessionRepository(drafts.draft),
            )
            assertEquals(10.minutes, restored.clocks.value.elapsed)
        }

    @Test
    fun `a second pause with the clock set back behind the session's start keeps the elapsed time`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(10.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(-60.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(5.minutes.inWholeMilliseconds)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            assertEquals(15.minutes, viewModel.clocks.value.elapsed)

            clock.advance(1.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            assertEquals(15.minutes, viewModel.clocks.value.elapsed)
        }

    @Test
    fun `a pause taken with the clock behind the session's start counts from that start`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(-60.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)
            clock.advance(70.minutes.inWholeMilliseconds)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            assertEquals(10.minutes, drafts.draft?.pausedDuration)
        }

    @Test
    fun `a paused session survives being reopened, because the pause is in the draft`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(1.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            val restored = viewModel(
                state = FakeSessionStateRepository(),
                drafts = FakeInProgressSessionRepository(drafts.draft),
            )

            assertTrue(restored.uiState.value.isPaused)
            assertEquals(1.minutes, restored.clocks.value.elapsed)
        }

    @Test
    fun `restoring a paused workout pauses the state machine, not just the header`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            val state = FakeSessionStateRepository()
            viewModel(state = state, drafts = FakeInProgressSessionRepository(drafts.draft))

            assertTrue(state.current is SessionState.Paused)
        }

    @Test
    fun `a pause that outlived the process ends on the first tap, not the second`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(1.minutes.inWholeMilliseconds)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            val state = FakeSessionStateRepository()
            val restored = viewModel(state = state, drafts = FakeInProgressSessionRepository(drafts.draft))
            clock.advance(10.minutes.inWholeMilliseconds)

            restored.onEvent(ActiveSessionEvent.PauseToggled)

            assertFalse(restored.uiState.value.isPaused)
            assertTrue(state.current is SessionState.Active)
            assertEquals(1.minutes, restored.clocks.value.elapsed)
        }

    @Test
    fun `a pause the store cannot write is reported rather than thrown`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)
            store.updateFailure = IllegalStateException("disk full")

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            assertEquals(ActiveSessionMessage.PAUSE_FAILED, viewModel.uiState.value.message)
            assertFalse(viewModel.uiState.value.isPaused)
        }

    @Test
    fun `a paused session takes no set-type change`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            viewModel.onEvent(ActiveSessionEvent.SetTypeChanged(BENCH_ROW, SetType.WARMUP))
            scheduler.advanceTimeBy(DRAFT_SETTLED)

            assertEquals(SetType.NORMAL, viewModel.uiState.value.entryOf(BENCH_ROW).setType)
            assertEquals(SetType.NORMAL, drafts.draft?.exercises?.first()?.sets?.single()?.setType)
        }

    @Test
    fun `a paused session takes no rating and no keystroke`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            viewModel.onEvent(ActiveSessionEvent.RpeChanged(BENCH_ROW, 85))
            viewModel.onEvent(ActiveSessionEvent.WeightChanged(BENCH_ROW, "100"))

            assertNull(viewModel.uiState.value.entryOf(BENCH_ROW).rpe)
            assertEquals("80", viewModel.uiState.value.entryOf(BENCH_ROW).weight)
        }

    @Test
    fun `a rest counting down moves the clocks and leaves the screen state alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            advanceRestTo(1.seconds)
            val before = viewModel.uiState.value

            advanceRestTo(30.seconds)

            assertSame(before, viewModel.uiState.value)
            assertEquals(RestTimerState.Running(59.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `logging a set starts the rest and raises the sheet`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
            assertTrue(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `with the sheet set to stay down, logging a set starts the rest under the dock`() =
        runTest {
            settings.setAutoOpenRestTimer(false)
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertTrue(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `with the sheet set to stay down, a sheet the user raised stays up over the next rest`() =
        runTest {
            settings.setAutoOpenRestTimer(false)
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `with the sheet set to stay down, a sheet that came down with its rest stays down over the next`() =
        runTest {
            settings.setAutoOpenRestTimer(false)
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)
            testScheduler.advanceTimeBy(91.seconds)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(viewModel.clocks.value.rest is RestTimerState.Running)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `the rest is the user's setting`() =
        runTest {
            settings.setDefaultRestDuration(3.minutes)
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(RestTimerState.Running(3.minutes, 3.minutes), viewModel.clocks.value.rest)
        }

    @Test
    fun `an exercise with a rest of its own overrides the setting`() =
        runTest {
            val viewModel = viewModel(
                catalogue = FakeExerciseRepository(listOf(BENCH.copy(defaultRest = 150L), INCLINE, FLY)),
            )

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(RestTimerState.Running(150.seconds, 150.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `the sheet says what the next set is expected to be`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(RestTarget(weight = 80_000_000L, reps = 5), viewModel.uiState.value.restTarget)
        }

    @Test
    fun `no rest is started between the members of a superset`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())

            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(INCLINE_ROW))

            assertEquals(RestTimerState.Idle, viewModel.clocks.value.rest)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `a set logged between two superset members is still written to the draft`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())

            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(INCLINE_ROW))

            assertEquals(RestTimerSnapshot.Idle, drafts.draft?.restTimer)
            assertTrue(drafts.draft?.exercises?.any { it.sessionExerciseId == INCLINE_ROW } == true)
        }

    @Test
    fun `the rest comes after the last member of a superset`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())

            viewModel.enter(weight = "20", reps = "15", sessionExerciseId = FLY_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(FLY_ROW))

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `ticking a logged set back on starts the rest, and un-ticking one does not`() =
        runTest {
            val viewModel = viewModel(store = benchStore())

            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = false),
            )

            assertEquals(RestTimerState.Idle, viewModel.clocks.value.rest)

            viewModel.onEvent(
                ActiveSessionEvent.SetCompletionToggled(BENCH_ROW, setId = 2L, isCompleted = true),
            )

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `adjusting moves the remainder and the total by the same step`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            testScheduler.advanceTimeBy(30.seconds)
            viewModel.onEvent(ActiveSessionEvent.RestAdjusted(15.seconds))

            assertEquals(RestTimerState.Running(75.seconds, 105.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `a rest paused from the sheet stops consuming time until it is resumed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            testScheduler.advanceTimeBy(30.seconds)
            viewModel.onEvent(ActiveSessionEvent.RestPauseToggled)
            testScheduler.advanceTimeBy(5.minutes)

            assertEquals(RestTimerState.Paused(60.seconds, 90.seconds), viewModel.clocks.value.rest)

            viewModel.onEvent(ActiveSessionEvent.RestPauseToggled)

            assertEquals(RestTimerState.Running(60.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `tapping the clock with no rest running starts one at the default length and raises the sheet`() =
        runTest {
            settings.setDefaultRestDuration(2.minutes)
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertEquals(RestTimerState.Running(2.minutes, 2.minutes), viewModel.clocks.value.rest)
            assertTrue(viewModel.uiState.value.isRestSheetOpen)
            assertNull(viewModel.uiState.value.restTarget)
            assertTrue(drafts.draft?.restTimer is RestTimerSnapshot.Running)
        }

    @Test
    fun `tapping the clock over a rest that is going brings the sheet back and leaves the countdown alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.RestAdjusted((-30).seconds))
            viewModel.onEvent(ActiveSessionEvent.RestSheetDismissed)
            val rest = viewModel.clocks.value.rest

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertTrue(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(rest, viewModel.clocks.value.rest)
        }

    @Test
    fun `tapping the clock over a paused rest does not restart it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.RestPauseToggled)
            viewModel.onEvent(ActiveSessionEvent.RestSheetDismissed)

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertTrue(viewModel.clocks.value.rest is RestTimerState.Paused)
            assertTrue(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `a rest started from the clock is published with its alarm, naming no set`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            val published = backgroundRest.current
            assertTrue(published?.rest is RestTimerSnapshot.Running)
            assertEquals(ACTIVE_SESSION_ID, published?.sessionId)
            assertNull(published?.exerciseName)
            assertNull(published?.setNumber)
        }

    @Test
    fun `the dock follows the exercise last typed into`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.WeightChanged(FLY_ROW, "20"))

            assertEquals(FLY_ROW, viewModel.uiState.value.workingExerciseId)
            assertEquals(FLY_ROW, viewModel.uiState.value.dockExercise?.sessionExerciseId)
        }

    @Test
    fun `the first rest of a user never asked raises the notification prompt, once`() =
        runTest {
            notificationPermission.allowed = false
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")

            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(viewModel.uiState.value.notificationPermissionRequest)
            assertTrue(settings.observe().first().notifications.permissionRequested)

            viewModel.onEvent(ActiveSessionEvent.NotificationPermissionRequestShown)
            viewModel.onEvent(ActiveSessionEvent.RestSkipped)
            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
        }

    @Test
    fun `an answer to the prompt publishes the rest going again`() =
        runTest {
            notificationPermission.allowed = false
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)
            viewModel.onEvent(ActiveSessionEvent.NotificationPermissionRequestShown)
            val before = backgroundRest.published.size

            notificationPermission.allowed = true
            viewModel.onEvent(ActiveSessionEvent.NotificationPermissionAnswered)

            assertEquals(before + 1, backgroundRest.published.size)
            assertEquals(backgroundRest.published[before - 1], backgroundRest.current)
        }

    @Test
    fun `no prompt for a user who has turned rest notifications off`() =
        runTest {
            notificationPermission.allowed = false
            settings.setNotificationEnabled(NotificationKind.REST_TIMER, enabled = false)
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertFalse(settings.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `a rest started from the clock after one ran out does not inherit its set`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            testScheduler.advanceTimeBy(91.seconds)

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertTrue(viewModel.clocks.value.rest is RestTimerState.Running)
            assertNull(viewModel.uiState.value.restTarget)
            assertNull(backgroundRest.current?.exerciseName)
            assertNull(backgroundRest.current?.setNumber)
        }

    @Test
    fun `tapping the clock on a workout on its way out starts nothing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertEquals(RestTimerState.Idle, viewModel.clocks.value.rest)
            assertNull(backgroundRest.current)
        }

    @Test
    fun `skipping ends the rest, closes the sheet and leaves the timer idle`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.RestSkipped)

            assertEquals(RestTimerState.Idle, viewModel.clocks.value.rest)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(RestTimerSnapshot.Idle, drafts.draft?.restTimer)
        }

    @Test
    fun `a rest left to run out finishes and takes the sheet down with it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            testScheduler.advanceTimeBy(91.seconds)

            assertEquals(RestTimerState.Finished, viewModel.clocks.value.rest)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(RestTimerSnapshot.Finished, drafts.draft?.restTimer)
        }

    @Test
    fun `swiping the sheet away leaves the countdown running, and it comes back on request`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.RestSheetDismissed)
            advanceRestTo(30.seconds)

            assertFalse(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(RestTimerState.Running(60.seconds, 90.seconds), viewModel.clocks.value.rest)

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)

            assertTrue(viewModel.uiState.value.isRestSheetOpen)
            assertEquals(RestTimerState.Running(60.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `leaving the screen arms the idle nudge`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.ScreenHidden)

            assertTrue(idleSession.isArmed)
        }

    @Test
    fun `coming back to the screen takes it down`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.ScreenHidden)

            viewModel.onEvent(ActiveSessionEvent.ScreenShown)

            assertFalse(idleSession.isArmed)
            assertEquals(
                listOf(RecordingIdleSessionMonitor.Call.ARMED, RecordingIdleSessionMonitor.Call.DISARMED),
                idleSession.calls,
            )
        }

    @Test
    fun `finishing the workout takes the idle nudge down`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.ScreenHidden)

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertFalse(idleSession.isArmed)
        }

    @Test
    fun `discarding the workout takes the idle nudge down`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.ScreenHidden)

            viewModel.onEvent(ActiveSessionEvent.DiscardConfirmed)

            assertFalse(idleSession.isArmed)
        }

    @Test
    fun `a finish that is refused leaves the nudge alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.ScreenHidden)

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertEquals(ActiveSessionMessage.NO_SETS_LOGGED, viewModel.uiState.value.message)
            assertTrue(idleSession.isArmed)
        }

    @Test
    fun `starting a rest hands the operating system the same deadline the draft gets`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(drafts.draft?.restTimer, backgroundRest.current?.rest)
            assertEquals(
                RestTimerSnapshot.Running(deadline = STARTED_AT + 90_000, total = 90.seconds),
                backgroundRest.current?.rest,
            )
        }

    @Test
    fun `the note says which set the lifter comes back to`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals("Bench press", backgroundRest.current?.exerciseName)
            assertEquals(2, backgroundRest.current?.setNumber)
            assertEquals(ACTIVE_SESSION_ID, backgroundRest.current?.sessionId)
        }

    @Test
    fun `the rest names its session with the row's creation time`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(SessionRef(ACTIVE_SESSION_ID, createdAt = STARTED_AT), backgroundRest.current?.session)
        }

    @Test
    fun `a rest that runs out after the session stopped being open is not published`() =
        runTest {
            val open = SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT)
            val state = FakeSessionStateRepository(open)
            val viewModel = viewModel(state = state)
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            runCurrent()
            state.update(SessionState.Idle)
            backgroundRest.set(null)
            val publications = backgroundRest.published.size

            testScheduler.advanceTimeBy(91.seconds)

            assertEquals(RestTimerState.Finished, viewModel.clocks.value.rest)
            assertEquals(publications, backgroundRest.published.size)
            assertNull(backgroundRest.current)
        }

    @Test
    fun `the ticks do not republish the rest`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            val publications = backgroundRest.published.size

            testScheduler.advanceTimeBy(30.seconds)

            assertEquals(publications, backgroundRest.published.size)
        }

    @Test
    fun `adjusting the rest republishes it, because the deadline moved`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.RestAdjusted(15.seconds))

            assertEquals(
                RestTimerSnapshot.Running(deadline = STARTED_AT + 105_000, total = 105.seconds),
                backgroundRest.current?.rest,
            )
        }

    @Test
    fun `pausing publishes a rest with nothing counting down to`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            advanceRestTo(30.seconds)

            viewModel.onEvent(ActiveSessionEvent.RestPauseToggled)

            assertEquals(RestTimerSnapshot.Paused(60.seconds, 90.seconds), backgroundRest.current?.rest)
        }

    @Test
    fun `skipping takes the note and the alarm down`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.RestSkipped)

            assertNull(backgroundRest.current)
        }

    @Test
    fun `a rest that runs out is published as finished, for the expiry to be settled once`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            testScheduler.advanceTimeBy(91.seconds)

            assertEquals(RestTimerSnapshot.Finished, backgroundRest.current?.rest)
        }

    @Test
    fun `no rest is published where no rest is started`() =
        runTest {
            val viewModel = viewModel(store = supersetStore())

            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(INCLINE_ROW))

            assertEquals(emptyList<Any?>(), backgroundRest.published)
        }

    @Test
    fun `finishing the workout takes the note down with it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertNull(backgroundRest.current)
        }

    @Test
    fun `discarding the workout takes the note down with it`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.DiscardConfirmed)

            assertNull(backgroundRest.current)
        }

    @Test
    fun `skip pressed on the notification stops the countdown this screen is running`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            skipRequests.skip(ACTIVE_SESSION_ID)

            assertEquals(RestTimerState.Idle, viewModel.clocks.value.rest)
            assertFalse(viewModel.uiState.value.isRestSheetOpen)
            assertNull(backgroundRest.current)
        }

    @Test
    fun `a skip for another session leaves this one's rest alone`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            skipRequests.skip(ACTIVE_SESSION_ID + 1)

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), viewModel.clocks.value.rest)
        }

    @Test
    fun `the draft carries the rest as a deadline rather than as a remainder`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(
                RestTimerSnapshot.Running(deadline = STARTED_AT + 90_000, total = 90.seconds),
                drafts.draft?.restTimer,
            )
        }

    @Test
    fun `the ticks do not rewrite the draft`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            val writes = drafts.saves.size

            testScheduler.advanceTimeBy(30.seconds)

            assertEquals(writes, drafts.saves.size)
        }

    @Test
    fun `a rest survives the process with the time that passed while it was dead taken off`() =
        runTest {
            val draft = restingDraft(deadline = STARTED_AT + 90_000)
            clock.now = STARTED_AT + 30_000

            val restored = viewModel(drafts = FakeInProgressSessionRepository(draft))

            assertEquals(RestTimerState.Running(60.seconds, 90.seconds), restored.clocks.value.rest)
            assertTrue(restored.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `with the sheet set to stay down, a rest that survived the process comes back under the dock`() =
        runTest {
            settings.setAutoOpenRestTimer(false)
            val draft = restingDraft(deadline = STARTED_AT + 90_000)
            clock.now = STARTED_AT + 30_000

            val restored = viewModel(drafts = FakeInProgressSessionRepository(draft))

            assertEquals(RestTimerState.Running(60.seconds, 90.seconds), restored.clocks.value.rest)
            assertFalse(restored.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `a rest whose deadline passed while the process was gone comes back finished`() =
        runTest {
            val draft = restingDraft(deadline = STARTED_AT + 90_000)
            clock.now = STARTED_AT + 10.minutes.inWholeMilliseconds

            val restored = viewModel(drafts = FakeInProgressSessionRepository(draft))

            assertEquals(RestTimerState.Finished, restored.clocks.value.rest)
            assertFalse(restored.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `a rest started while the draft was still being read is not restored over`() =
        runTest {
            val gated = FakeInProgressSessionRepository(
                restingDraft(deadline = STARTED_AT + 90_000),
            ).apply { holdLoad() }
            clock.now = STARTED_AT + 30_000
            val viewModel = viewModel(drafts = gated)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            val started = viewModel.clocks.value.rest

            gated.releaseLoad()
            runCurrent()

            assertEquals(RestTimerState.Running(90.seconds, 90.seconds), started)
            assertEquals(started, viewModel.clocks.value.rest)
            assertTrue(viewModel.uiState.value.isRestSheetOpen)
        }

    @Test
    fun `a restored rest still knows what set is coming`() =
        runTest {
            val restored = viewModel(
                store = benchStore(),
                drafts = FakeInProgressSessionRepository(restingDraft(deadline = STARTED_AT + 90_000)),
            )

            assertEquals(RestTarget(weight = 70_000_000L, reps = 8), restored.uiState.value.restTarget)
        }

    @Test
    fun `a rest started from the clock is saved naming no exercise`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.RestWindowRequested)
            runCurrent()

            assertTrue(drafts.draft?.restTimer is RestTimerSnapshot.Running)
            assertNull(drafts.draft?.currentExerciseIndex)
        }

    @Test
    fun `a restored rest that followed no set is not credited to the first exercise`() =
        runTest {
            val restored = viewModel(
                store = benchStore(),
                drafts = FakeInProgressSessionRepository(
                    restingDraft(deadline = STARTED_AT + 90_000).copy(currentExerciseIndex = null),
                ),
            )

            assertTrue(restored.clocks.value.rest is RestTimerState.Running)
            assertTrue(restored.uiState.value.isRestSheetOpen)
            assertNull(restored.uiState.value.restTarget)
            assertNull(backgroundRest.current?.exerciseName)
        }

    @Test
    fun `a half-typed set is saved to the draft`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")

            val entry = drafts.draft?.exercises?.first()?.sets?.single()
            assertEquals(80_000_000L, entry?.weight)
            assertEquals(5, entry?.reps)
            assertFalse(entry?.isCompleted ?: true)
        }

    @Test
    fun `every exercise's half-typed set is saved, not just one`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5", sessionExerciseId = BENCH_ROW)
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)

            assertEquals(
                listOf(80_000_000L, 30_000_000L),
                drafts.draft?.exercises.orEmpty().flatMap { it.sets }.map { it.weight },
            )
        }

    @Test
    fun `the draft is read back when the screen is reopened`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5", sessionExerciseId = BENCH_ROW)
            viewModel.enter(weight = "30", reps = "12", sessionExerciseId = INCLINE_ROW)

            val restored = viewModel(drafts = FakeInProgressSessionRepository(drafts.draft))

            assertEquals("80", restored.uiState.value.entryOf(BENCH_ROW).weight)
            assertEquals("30", restored.uiState.value.entryOf(INCLINE_ROW).weight)
            assertEquals("12", restored.uiState.value.entryOf(INCLINE_ROW).reps)
        }

    @Test
    fun `a draft belonging to another session is left alone`() =
        runTest {
            val other = ActiveSession(sessionId = ACTIVE_SESSION_ID + 1, startedAt = STARTED_AT)
            val store = FakeInProgressSessionRepository(other)

            val viewModel = viewModel(drafts = store)

            assertEquals(BENCH, viewModel.uiState.value.exercises.first().exercise)
            assertEquals(SetEntry(), viewModel.uiState.value.entryOf(BENCH_ROW))
        }

    @Test
    fun `nothing is written to the draft once the workout is over`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            assertNotNull(viewModel.uiState.value.finishedSessionId)
            assertNull(drafts.draft)
        }

    @Test
    fun `a draft that cannot be written costs a place, not a set`() =
        runTest {
            val store = pushDayStore()
            drafts.saveFailure = IllegalStateException("disk full")
            val viewModel = viewModel(store = store)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(1, store.logged.size)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `typing a number writes the draft once, not once per keystroke`() =
        runTest {
            val viewModel = viewModel()

            listOf("7", "75").forEach { viewModel.onEvent(ActiveSessionEvent.WeightChanged(BENCH_ROW, it)) }
            listOf("1", "10").forEach { viewModel.onEvent(ActiveSessionEvent.RepsChanged(BENCH_ROW, it)) }
            assertTrue(drafts.saves.isEmpty())

            scheduler.advanceTimeBy(DRAFT_SETTLED)

            assertEquals(1, drafts.saves.size)
            assertEquals(75_000_000L, drafts.draft?.exercises?.first()?.sets?.single()?.weight)
        }

    @Test
    fun `logging a set writes the draft immediately, without waiting out the typing`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.WeightChanged(BENCH_ROW, "80"))
            viewModel.onEvent(ActiveSessionEvent.RepsChanged(BENCH_ROW, "5"))

            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(1, drafts.saves.size)

            scheduler.advanceTimeBy(DRAFT_SETTLED)
            assertEquals(1, drafts.saves.size)
        }

    @Test
    fun `ending asks first`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.FinishRequested)

            assertTrue(viewModel.uiState.value.confirmingFinish)
            assertFalse(viewModel.uiState.value.isFinishing)
            assertNull(viewModel.uiState.value.finishedSessionId)
        }

    @Test
    fun `confirming the end finishes and takes the question down`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.FinishRequested)
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertFalse(viewModel.uiState.value.confirmingFinish)
            assertEquals(ACTIVE_SESSION_ID, viewModel.uiState.value.finishedSessionId)
        }

    @Test
    fun `keeping training leaves the workout running`() =
        runTest {
            val state = FakeSessionStateRepository()
            val viewModel = viewModel(state = state)
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.FinishRequested)
            viewModel.onEvent(ActiveSessionEvent.FinishDismissed)

            assertFalse(viewModel.uiState.value.confirmingFinish)
            assertNull(viewModel.uiState.value.finishedSessionId)
            assertTrue(state.current is SessionState.Active)
        }

    @Test
    fun `with nothing logged END goes straight to the refusal rather than asking`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.FinishRequested)

            assertFalse(viewModel.uiState.value.confirmingFinish)
            assertEquals(ActiveSessionMessage.NO_SETS_LOGGED, viewModel.uiState.value.message)
        }

    @Test
    fun `finishing a session with sets reports the session to recap`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertEquals(ACTIVE_SESSION_ID, viewModel.uiState.value.finishedSessionId)
        }

    @Test
    fun `ending the workout writes the correction the user never left the row to save`() =
        runTest {
            val store = benchStore()
            val write = CompletableDeferred<Unit>()
            store.beforeUpdate = { write.await() }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "72.5"))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertNull(
                "the session is not closed out over a correction still going in",
                viewModel.uiState.value.finishedSessionId,
            )
            write.complete(Unit)

            assertEquals(72_500_000L, store.stored.first { it.id == 1L }.weight)
            assertNotNull(viewModel.uiState.value.finishedSessionId)
        }

    @Test
    fun `finishing with nothing logged is refused inline and goes nowhere`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertEquals(ActiveSessionMessage.NO_SETS_LOGGED, viewModel.uiState.value.message)
            assertNull(viewModel.uiState.value.finishedSessionId)
            assertFalse(viewModel.uiState.value.isFinishing)
        }

    @Test
    fun `END is inert while a set write is in flight`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")

            assertTrue(viewModel.uiState.value.canFinish)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            assertTrue(viewModel.uiState.value.canFinish)
        }

    @Test
    fun `a finish dispatched during a set write is ignored`() =
        runTest {
            val viewModel = viewModel(
                store = pushDayStore().apply { insertFailure = IllegalStateException("slow disk") },
            )
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertNull(viewModel.uiState.value.finishedSessionId)
        }

    @Test
    fun `a refused finish leaves the session running`() =
        runTest {
            val state = FakeSessionStateRepository()
            val viewModel = viewModel(state = state)

            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            assertTrue(state.current is SessionState.Active)
        }

    @Test
    fun `pausing is ignored once the workout is on its way out`() =
        runTest {
            val state = FakeSessionStateRepository()
            val viewModel = viewModel(state = state)
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            assertFalse(viewModel.uiState.value.isPaused)
            assertNull(viewModel.uiState.value.message)
            assertTrue(state.current is SessionState.Finished)
        }

    @Test
    fun `renaming is ignored once the workout is on its way out`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)
            viewModel.onEvent(ActiveSessionEvent.NameChanged("Leg day"))
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.NameConfirmed)

            assertEquals("Push day · Upper", viewModel.uiState.value.header?.name)
            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `the rename dialog does not open over a workout on its way out`() =
        runTest {
            val viewModel = viewModel()
            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

            viewModel.onEvent(ActiveSessionEvent.NameEditRequested)

            assertNull(viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `discarding asks first`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.DiscardRequested)

            assertTrue(viewModel.uiState.value.confirmingDiscard)
            assertFalse(viewModel.uiState.value.isDiscarded)
        }

    @Test
    fun `confirming a discard deletes the session and everything under it`() =
        runTest {
            val store = pushDayStore(sets = listOf(loggedSet(id = 1, sessionExerciseId = 1, setNumber = 1)))
            val state = FakeSessionStateRepository(
                SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT),
            )
            val viewModel = viewModel(store = store, state = state)

            viewModel.onEvent(ActiveSessionEvent.DiscardRequested)
            viewModel.onEvent(ActiveSessionEvent.DiscardConfirmed)

            assertTrue(viewModel.uiState.value.isDiscarded)
            assertEquals(SessionState.Idle, state.current)
            assertEquals(1, drafts.clearCount)
        }

    @Test
    fun `a confirmed discard takes the dialog with it`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(ActiveSessionEvent.DiscardRequested)
            viewModel.onEvent(ActiveSessionEvent.DiscardConfirmed)

            assertFalse(viewModel.uiState.value.confirmingDiscard)
        }

    @Test
    fun `dismissing the confirmation keeps the workout`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.DiscardRequested)
            viewModel.onEvent(ActiveSessionEvent.DiscardDismissed)

            assertFalse(viewModel.uiState.value.confirmingDiscard)
            assertFalse(viewModel.uiState.value.isDiscarded)
            assertNotNull(viewModel.uiState.value.header)
        }

    @Test
    fun `each set is shown against the same set of the last session that had this exercise`() =
        runTest {
            val store = benchStore()
            store.setPreviousSets(mapOf(BENCH.id to previousSets(60_000_000L to 10, 70_000_000L to 8)))

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            assertEquals(
                listOf(60_000_000L to 10, 70_000_000L to 8),
                row.sets.map { it.previous?.weight to it.previous?.reps },
            )
        }

    @Test
    fun `the entry row is shown what the next set was last time`() =
        runTest {
            val store = benchStore()
            store.setPreviousSets(
                mapOf(BENCH.id to previousSets(60_000_000L to 10, 70_000_000L to 8, 75_000_000L to 6)),
            )

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            assertEquals(75_000_000L, row.entryPrevious?.weight)
            assertEquals(6, row.entryPrevious?.reps)
        }

    @Test
    fun `an exercise never performed says so rather than drawing an empty column`() =
        runTest {
            val store = benchStore()

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            assertFalse(row.hasHistory)
            assertTrue(row.sets.all { it.previous == null })
            assertNull(row.entryPrevious)
        }

    @Test
    fun `history and a short reference are two different states`() =
        runTest {
            val store = benchStore()
            store.setPreviousSets(mapOf(BENCH.id to previousSets(60_000_000L to 10)))

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            assertTrue(row.hasHistory)
            assertEquals(60_000_000L, row.sets[0].previous?.weight)
            assertNull(row.sets[1].previous)
            assertNull(row.entryPrevious)
        }

    @Test
    fun `a warm-up takes no reference, and the working sets keep theirs`() =
        runTest {
            val store = FakeActiveSessionStore(
                session = runningSession(),
                exercises = listOf(activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)),
                sets = listOf(
                    loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 12, weight = 40_000_000L)
                        .copy(setType = SetType.WARMUP),
                    loggedSet(id = 2L, sessionExerciseId = BENCH_ROW, setNumber = 2, reps = 10, weight = 80_000_000L),
                ),
            )
            store.setPreviousSets(mapOf(BENCH.id to previousSets(75_000_000L to 10, 80_000_000L to 8)))

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            assertNull(row.sets[0].previous)
            assertEquals(75_000_000L, row.sets[1].previous?.weight)
            assertEquals(80_000_000L, row.entryPrevious?.weight)
        }

    @Test
    fun `retyping a row as a warm-up gives up its reference straight away`() =
        runTest {
            val store = benchStore()
            store.setPreviousSets(mapOf(BENCH.id to previousSets(60_000_000L to 10, 70_000_000L to 8)))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.SetEditTypeChanged(BENCH_ROW, 1L, SetType.WARMUP))

            val row = viewModel.uiState.value.rowOf(BENCH_ROW)
            assertNull(row.sets[0].previous)
            assertEquals(60_000_000L, row.sets[1].previous?.weight)
        }

    @Test
    fun `a ten-exercise workout reads its history once, not once per exercise`() =
        runTest {
            val store = FakeActiveSessionStore(
                session = runningSession(),
                exercises = (1..10).map {
                    activeExercise(
                        id = it.toLong(),
                        exerciseId = it.toLong(),
                        position = it - 1,
                    )
                },
            )

            val state = viewModel(store = store).uiState.value

            assertEquals(10, state.exercises.size)
            assertEquals(1, store.previousSetsReads)
        }

    @Test
    fun `a session running on disk but not in the state machine is picked back up`() =
        runTest {
            val state = FakeSessionStateRepository(SessionState.Idle)
            val store = pushDayStore()
            val viewModel = viewModel(store = store, state = state)

            viewModel.enter(weight = "80", reps = "5")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertTrue(state.current is SessionState.Active)
            assertEquals(1, store.logged.size)
        }

    @Test
    fun `a link to a missing session leaves the paused workout paused`() =
        runTest {
            val paused = SessionState.Paused(sessionId = ACTIVE_SESSION_ID, pausedAt = STARTED_AT)
            val state = FakeSessionStateRepository(paused)

            val page = viewModel(store = runningWithASet(), state = state, savedState = route(MISSING_SESSION_ID))

            assertEquals(paused, state.current)
            assertTrue(page.uiState.value.isMissing)
        }

    @Test
    fun `a link to a missing session does not adopt the workout a restart left in progress`() =
        runTest {
            val state = FakeSessionStateRepository(SessionState.Idle)

            viewModel(store = runningWithASet(), state = state, savedState = route(MISSING_SESSION_ID))

            assertEquals(SessionState.Idle, state.current)
        }

    @Test
    fun `discard and finish on a page for a missing session leave the workout stored and in progress`() =
        runTest {
            listOf(
                SessionState.Paused(sessionId = ACTIVE_SESSION_ID, pausedAt = STARTED_AT),
                SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT),
            ).forEach { running ->
                assertUntouchedBy(route(MISSING_SESSION_ID), running)
            }
        }

    @Test
    fun `discard and finish on a page for a finished session leave the workout stored and in progress`() =
        runTest {
            listOf(
                SessionState.Paused(sessionId = ACTIVE_SESSION_ID, pausedAt = STARTED_AT),
                SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT),
            ).forEach { running ->
                assertUntouchedBy(route(FINISHED_SESSION_ID), running)
            }
        }

    @Test
    fun `a page for a finished session draws as gone rather than as the workout`() =
        runTest {
            val state = FakeSessionStateRepository(
                SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT),
            )

            val page = viewModel(store = runningWithASet(), state = state, savedState = route(FINISHED_SESSION_ID))

            assertTrue(page.uiState.value.isMissing)
            assertNull(page.uiState.value.header)
        }

    @Test
    fun `the back gesture's question is not raised over a page for a session that is not running`() =
        runTest {
            val page = viewModel(store = runningWithASet(), savedState = route(MISSING_SESSION_ID))

            page.onEvent(ActiveSessionEvent.DiscardRequested)

            assertFalse(page.uiState.value.confirmingDiscard)
        }

    @Test
    fun `a page for a session that is over writes no draft over the running workout's`() =
        runTest {
            val running = ActiveSession(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT)
            val drafts = FakeInProgressSessionRepository(running)
            val store = FakeActiveSessionStore(
                session = finishedSession(),
                exercises = listOf(
                    activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)
                        .copy(sessionId = FINISHED_SESSION_ID),
                ),
            )

            val page = viewModel(store = store, drafts = drafts, savedState = route(FINISHED_SESSION_ID))
            page.enter(weight = "80", reps = "5")

            assertTrue(drafts.saves.isEmpty())
            assertEquals(running, drafts.draft)
        }

    @Test
    fun `the workout's own page still saves its draft`() =
        runTest {
            val viewModel = viewModel()

            viewModel.enter(weight = "80", reps = "5")

            assertEquals(ACTIVE_SESSION_ID, drafts.draft?.sessionId)
        }

    /**
     * Opens a page on [page] while workout 7 is [running], sends it everything that ends a workout, and asserts workout
     * 7 is exactly as it was.
     */
    private fun TestScope.assertUntouchedBy(
        page: SavedStateHandle,
        running: SessionState,
    ) {
        val store = runningWithASet()
        val state = FakeSessionStateRepository(running)
        val viewModel = viewModel(store = store, state = state, savedState = page)

        viewModel.onEvent(ActiveSessionEvent.PauseToggled)
        viewModel.onEvent(ActiveSessionEvent.DiscardRequested)
        viewModel.onEvent(ActiveSessionEvent.DiscardConfirmed)
        viewModel.onEvent(ActiveSessionEvent.FinishRequested)
        viewModel.onEvent(ActiveSessionEvent.FinishConfirmed)

        assertEquals(running, state.current)
        assertEquals(runningSession(), store.current)
        assertEquals(1, store.stored.size)
        assertFalse(viewModel.uiState.value.isDiscarded)
        assertNull(viewModel.uiState.value.finishedSessionId)
    }

    /** Workout 7 — the push day — with one set logged on the bench. */
    private fun runningWithASet() =
        FakeActiveSessionStore(
            session = runningSession(),
            exercises = listOf(activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)),
            sets = listOf(
                loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 5, weight = 80_000_000L),
            ),
            others = listOf(finishedSession()),
        )

    /** A workout from the week before, closed out and on disk. */
    private fun finishedSession() =
        aSession(
            id = FINISHED_SESSION_ID,
            name = "Pull day",
            completedAt = STARTED_AT - 1,
            isInProgress = false,
            lastActiveAt = STARTED_AT - 1,
            createdAt = STARTED_AT - WEEK_MILLIS,
            updatedAt = STARTED_AT - 1,
        )

    /** The destination's arguments for a page about [sessionId], the way a link supplies them. */
    private fun route(sessionId: Long) = SavedStateHandle(mapOf("sessionId" to sessionId))

    @Test
    fun `an exercise with history carries the engine's target for its next set`() =
        runTest {
            val store = benchStore()
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6, 80_000_000L to 6)))

            val row = viewModel(store = store).uiState.value.rowOf(BENCH_ROW)

            val target = checkNotNull(row.target) { "expected a target for an exercise with history" }
            assertEquals(82_500_000L, target.weight)
            assertEquals(3, target.reps)
            assertEquals(SuggestionReason.INCREASE, target.reason)
            assertEquals(80_000_000L, target.previousWeight)
            assertEquals(listOf(6, 6), target.basis.sets.map(WorkoutSet::reps))
            assertEquals(listOf(BENCH.id), history.requestedPerformances)
            assertEquals(listOf(ACTIVE_SESSION_ID), history.requestedExclusions)
        }

    @Test
    fun `negative - an exercise with no history has no target, and the row is as it was`() =
        runTest {
            val row = viewModel(store = benchStore()).uiState.value.rowOf(BENCH_ROW)

            assertNull(row.target)
            assertEquals(SetEntry(), row.entry)
        }

    @Test
    fun `filling the target writes its figures into the entry as text, and nothing else`() =
        runTest {
            val store = benchStore()
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6, 80_000_000L to 6)))
            val viewModel = viewModel(store = store)
            viewModel.onEvent(ActiveSessionEvent.RpeChanged(BENCH_ROW, 80))

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))
            scheduler.advanceTimeBy(DRAFT_SETTLED)

            val entry = viewModel.uiState.value.entryOf(BENCH_ROW)
            assertEquals("82.5", entry.weight)
            assertEquals("3", entry.reps)
            assertEquals(80, entry.rpe)
            assertNull(entry.error)
            assertTrue(viewModel.uiState.value.rowOf(BENCH_ROW).canLogEntry)
            assertTrue(store.logged.isEmpty())
            assertEquals(82_500_000L, drafts.saves.last().exercises.single().sets.last().weight)
        }

    @Test
    fun `filling the target leaves a field the lifter already typed into alone`() =
        runTest {
            val store = benchStore()
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6, 80_000_000L to 6)))
            val viewModel = viewModel(store = store)
            viewModel.onEvent(ActiveSessionEvent.WeightChanged(BENCH_ROW, "90"))

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))

            val entry = viewModel.uiState.value.entryOf(BENCH_ROW)
            assertEquals("90", entry.weight)
            assertEquals("3", entry.reps)
        }

    @Test
    fun `a filled target is in the unit the lifter types in`() =
        runTest {
            val store = benchStore()
            val settings = FakeUserPreferencesRepository(
                UserPreferences(unitSystem = UnitSystem.IMPERIAL, barWeight = LB_45),
            )
            history.setPerformances(BENCH.id, PastPerformance(previousSets(LB_100 to 6, LB_100 to 6)))
            val viewModel = viewModel(store = store, settings = settings)

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))

            assertEquals("105", viewModel.uiState.value.entryOf(BENCH_ROW).weight)
        }

    @Test
    fun `negative - filling a target that is not there changes nothing`() =
        runTest {
            val viewModel = viewModel(store = benchStore())

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))

            assertEquals(SetEntry(), viewModel.uiState.value.entryOf(BENCH_ROW))
        }

    @Test
    fun `negative - a paused session takes no target, as it takes no typing`() =
        runTest {
            val store = benchStore()
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6)))
            val viewModel = viewModel(store = store)
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))

            assertEquals(SetEntry(), viewModel.uiState.value.entryOf(BENCH_ROW))
        }

    @Test
    fun `the history is read once per exercise, not once per keystroke or per set`() =
        runTest {
            val store = pushDayStore()
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6)))
            val viewModel = viewModel(store = store)

            viewModel.enter("82.5", "3")
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))
            viewModel.enter("82.5", "3")

            assertEquals(listOf(BENCH.id, INCLINE.id, FLY.id), history.requestedPerformances)
            assertEquals(82_500_000L, viewModel.uiState.value.rowOf(BENCH_ROW).target?.weight)
        }

    @Test
    fun `an exercise added mid-workout gets its target too`() =
        runTest {
            val store = benchStore()
            history.setPerformances(PUSHDOWN.id, PastPerformance(previousSets(30_000_000L to 4)))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(ActiveSessionEvent.ExercisesPicked(listOf(PUSHDOWN.id)))

            assertTrue(PUSHDOWN.id in history.requestedPerformances)
            val pushdown = viewModel.uiState.value.exercises.last()
            assertEquals(PUSHDOWN.id, pushdown.exercise?.id)
            assertEquals(SuggestionReason.ADD_REP, pushdown.target?.reason)
        }

    @Test
    fun `a session id that no longer resolves draws as missing rather than as loading`() =
        runTest {
            val state = viewModel(store = FakeActiveSessionStore()).uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isMissing)
        }

    /**
     * Types a weight and a rep count into one exercise's entry row, one field at a time, then stops typing for long
     * enough that the draft is written.
     */
    private fun ActiveSessionViewModel.enter(
        weight: String,
        reps: String,
        sessionExerciseId: Long = BENCH_ROW,
    ) {
        onEvent(ActiveSessionEvent.WeightChanged(sessionExerciseId, weight))
        onEvent(ActiveSessionEvent.RepsChanged(sessionExerciseId, reps))
        scheduler.advanceTimeBy(DRAFT_SETTLED)
    }

    /** Types a timed exercise's fields. */
    private fun ActiveSessionViewModel.enterTimed(
        duration: String = "",
        distance: String = "",
        sessionExerciseId: Long = BENCH_ROW,
    ) {
        if (distance.isNotEmpty()) onEvent(ActiveSessionEvent.DistanceChanged(sessionExerciseId, distance))
        if (duration.isNotEmpty()) onEvent(ActiveSessionEvent.DurationChanged(sessionExerciseId, duration))
        scheduler.advanceTimeBy(DRAFT_SETTLED)
    }

    /** The bench, re-catalogued as an exercise logged by time: a plank's mode, or a run's. */
    private fun timedCatalogue(type: ExerciseType) = FakeExerciseRepository(exercises = listOf(BENCH.copy(type = type)))

    /** A set of a timed exercise under the bench's slot: a time, and no weight or reps. */
    private fun timedSet(
        id: Long,
        setNumber: Int,
        duration: Long?,
        isCompleted: Boolean = true,
    ) = loggedSet(
        id = id,
        sessionExerciseId = BENCH_ROW,
        setNumber = setNumber,
        reps = null,
        weight = null,
        isCompleted = isCompleted,
    ).copy(duration = duration)

    /** A stored set's weight as the table draws it. */
    private fun WorkoutSet.weightText(): String = weight?.let { formatWeightValue(it, UnitSystem.METRIC) }.orEmpty()

    /** The exercise's row on screen. */
    private fun ActiveSessionUiState.rowOf(sessionExerciseId: Long): SessionExerciseRow =
        exercises.first { it.sessionExerciseId == sessionExerciseId }

    /** What is half-typed against one exercise. */
    private fun ActiveSessionUiState.entryOf(sessionExerciseId: Long): SetEntry = rowOf(sessionExerciseId).entry

    /**
     * What an exercise did last time, as the store hands it over: completed working sets in the order they were
     * performed, numbered from 1.
     */
    private fun previousSets(vararg sets: Pair<Long, Int>): List<WorkoutSet> =
        sets.mapIndexed { index, (weight, reps) ->
            loggedSet(
                id = 100L + index,
                sessionExerciseId = PREVIOUS_ROW,
                setNumber = index + 1,
                reps = reps,
                weight = weight,
            )
        }

    /** Bench, incline and fly, in that order, with whatever has been logged so far. */
    private fun pushDayStore(sets: List<WorkoutSet> = emptyList()) =
        FakeActiveSessionStore(
            session = runningSession(),
            exercises = listOf(
                activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0),
                activeExercise(id = INCLINE_ROW, exerciseId = INCLINE.id, position = 1),
                activeExercise(id = FLY_ROW, exerciseId = FLY.id, position = 2),
            ),
            sets = sets,
        )

    /** The bench alone, with two sets logged against it: 60 x 10 and 70 x 8. */
    private fun benchStore() =
        FakeActiveSessionStore(
            session = runningSession(),
            exercises = listOf(activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)),
            sets = listOf(
                loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 10, weight = 60_000_000L),
                loggedSet(id = 2L, sessionExerciseId = BENCH_ROW, setNumber = 2, reps = 8, weight = 70_000_000L),
            ),
        )

    /** The same, with a third set on the end. */
    private fun threeSetStore() =
        FakeActiveSessionStore(
            session = runningSession(),
            exercises = listOf(activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0)),
            sets = listOf(
                loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 10, weight = 60_000_000L),
                loggedSet(id = 2L, sessionExerciseId = BENCH_ROW, setNumber = 2, reps = 8, weight = 70_000_000L),
                loggedSet(id = 3L, sessionExerciseId = BENCH_ROW, setNumber = 3, reps = 6, weight = 75_000_000L),
            ),
        )

    /** The same push day, with the incline and the fly already run as a superset. */
    private fun supersetStore() =
        FakeActiveSessionStore(
            session = runningSession(),
            exercises = listOf(
                activeExercise(id = BENCH_ROW, exerciseId = BENCH.id, position = 0),
                activeExercise(id = INCLINE_ROW, exerciseId = INCLINE.id, position = 1, supersetGroup = 0),
                activeExercise(id = FLY_ROW, exerciseId = FLY.id, position = 2, supersetGroup = 0),
            ),
        )

    /** Advances virtual time. */
    private fun TestScope.advanceRestTo(offset: Duration) {
        testScheduler.advanceTimeBy(offset)
        testScheduler.runCurrent()
    }

    /** A draft written mid-rest: the bench, with one rest in flight counting to [deadline]. */
    private fun restingDraft(deadline: Long) =
        ActiveSession(
            sessionId = ACTIVE_SESSION_ID,
            startedAt = STARTED_AT,
            exercises = listOf(
                ActiveExercise(
                    exerciseId = BENCH.id,
                    sessionExerciseId = BENCH_ROW,
                    sets = listOf(
                        ActiveSet(id = 2L, reps = 8, weight = 70_000_000L, isCompleted = true, completedAt = 1L),
                    ),
                ),
            ),
            currentExerciseIndex = 0,
            restTimer = RestTimerSnapshot.Running(deadline = deadline, total = 90.seconds),
        )

    @Test
    fun `a push day is offered a warm-up and a cool-down`() =
        runTest {
            val state = viewModel(catalogue = mobilityCatalogue()).uiState.value

            assertTrue(state.warmup!!.movements.isNotEmpty())
            assertTrue(state.cooldown!!.movements.isNotEmpty())
            assertTrue(state.warmup!!.isExpanded)
        }

    @Test
    fun `the setting turned off draws no cards`() =
        runTest {
            val state = viewModel(
                catalogue = mobilityCatalogue(),
                settings = FakeUserPreferencesRepository(UserPreferences(warmupSuggestions = false)),
            ).uiState.value

            assertNull(state.warmup)
            assertNull(state.cooldown)
        }

    @Test
    fun `accepting the warm-up puts its movements in front of the workout`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            val suggested = viewModel.uiState.value.warmup!!.movements.map(MobilityMovement::exerciseId)

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            val layout = store.getExercises(ACTIVE_SESSION_ID).first().sortedBy(SessionExercise::position)
            assertEquals(suggested, layout.take(suggested.size).map(SessionExercise::exerciseId))
            assertEquals(
                listOf(BENCH.id, INCLINE.id, FLY.id),
                layout.drop(suggested.size).map(SessionExercise::exerciseId),
            )
        }

    @Test
    fun `accepting the warm-up writes its ramp-up as warm-up sets on the lift`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 5, weight = 80_000_000L),
                ),
            )
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            val bench = store.getSetsForSession(ACTIVE_SESSION_ID).first()
                .filter { it.sessionExerciseId == BENCH_ROW }
                .sortedBy(WorkoutSet::setNumber)
            assertEquals(listOf(1, 2, 3), bench.map(WorkoutSet::setNumber))
            assertEquals(
                listOf(SetType.NORMAL, SetType.WARMUP, SetType.WARMUP),
                bench.map(WorkoutSet::setType),
            )
            assertEquals(listOf(true, false, false), bench.map(WorkoutSet::isCompleted))
        }

    @Test
    fun `the ramp-up goes in front of the working sets a template laid down`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(
                        id = 1L,
                        sessionExerciseId = BENCH_ROW,
                        setNumber = 1,
                        weight = 80_000_000L,
                        isCompleted = false,
                    ),
                    loggedSet(
                        id = 2L,
                        sessionExerciseId = BENCH_ROW,
                        setNumber = 2,
                        weight = 80_000_000L,
                        isCompleted = false,
                    ),
                ),
            )
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            val bench = store.getSetsForSession(ACTIVE_SESSION_ID).first()
                .filter { it.sessionExerciseId == BENCH_ROW }
                .sortedBy(WorkoutSet::setNumber)
            assertEquals(listOf(1, 2, 3, 4), bench.map(WorkoutSet::setNumber))
            assertEquals(
                listOf(40_000_000L, 60_000_000L, 80_000_000L, 80_000_000L),
                bench.map(WorkoutSet::weight),
            )
            assertEquals(
                listOf(SetType.WARMUP, SetType.WARMUP, SetType.NORMAL, SetType.NORMAL),
                bench.map(WorkoutSet::setType),
            )
        }

    @Test
    fun `a ramp-up already in the table is not read as the working weight`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            val offered = viewModel.uiState.value.warmup!!.rampUp.map { it.weight }

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            assertEquals(offered, viewModel.uiState.value.warmup!!.rampUp.map { it.weight })
        }

    @Test
    fun `accepting the cool-down puts its movements on the end`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            val suggested = viewModel.uiState.value.cooldown!!.movements.map(MobilityMovement::exerciseId)

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.COOLDOWN))

            val layout = store.getExercises(ACTIVE_SESSION_ID).first().sortedBy(SessionExercise::position)
            assertEquals(suggested, layout.takeLast(suggested.size).map(SessionExercise::exerciseId))
        }

    @Test
    fun `a card that has been accepted folds itself away and says so`() =
        runTest {
            val viewModel = viewModel(catalogue = mobilityCatalogue())

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            val card = viewModel.uiState.value.warmup!!
            assertTrue(card.isAdded)
            assertTrue(!card.isExpanded)
            assertTrue(!card.canAdd)
        }

    @Test
    fun `accepting it twice does not add it twice`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            val suggested = viewModel.uiState.value.warmup!!.movements.size

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))
            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            assertEquals(3 + suggested, store.getExercises(ACTIVE_SESSION_ID).first().size)
        }

    @Test
    fun `taking the warm-up again after cutting its movements does not ramp up twice`() =
        runTest {
            val store = pushDayStore(
                sets = listOf(
                    loggedSet(id = 1L, sessionExerciseId = BENCH_ROW, setNumber = 1, reps = 5, weight = 80_000_000L),
                ),
            )
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            val suggested = viewModel.uiState.value.warmup!!.movements.map(MobilityMovement::exerciseId).toSet()

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))
            store.getExercises(ACTIVE_SESSION_ID).first()
                .filter { it.exerciseId in suggested }
                .forEach { store.deleteExercise(it.id) }
            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            val bench = store.getSetsForSession(ACTIVE_SESSION_ID).first()
                .filter { it.sessionExerciseId == BENCH_ROW }
            assertEquals(2, bench.count { it.setType == SetType.WARMUP })
        }

    @Test
    fun `a dismissed card goes and does not come back`() =
        runTest {
            val viewModel = viewModel(catalogue = mobilityCatalogue())

            viewModel.onEvent(ActiveSessionEvent.MobilityDismissed(MobilityKind.WARMUP))

            assertNull(viewModel.uiState.value.warmup)
            assertNotNull(viewModel.uiState.value.cooldown)
        }

    @Test
    fun `folding a card shut leaves it on the page`() =
        runTest {
            val viewModel = viewModel(catalogue = mobilityCatalogue())

            viewModel.onEvent(ActiveSessionEvent.MobilityExpanded(MobilityKind.WARMUP, expanded = false))

            assertTrue(!viewModel.uiState.value.warmup!!.isExpanded)
            viewModel.onEvent(ActiveSessionEvent.MobilityExpanded(MobilityKind.WARMUP, expanded = true))
            assertTrue(viewModel.uiState.value.warmup!!.isExpanded)
        }

    @Test
    fun `a paused workout takes no suggestion`() =
        runTest {
            val store = pushDayStore()
            val viewModel = viewModel(store = store, catalogue = mobilityCatalogue())
            viewModel.onEvent(ActiveSessionEvent.PauseToggled)

            viewModel.onEvent(ActiveSessionEvent.MobilityAccepted(MobilityKind.WARMUP))

            assertEquals(3, store.getExercises(ACTIVE_SESSION_ID).first().size)
        }

    @Test
    fun `the same session is suggested the same movements after a process death`() =
        runTest {
            val store = pushDayStore()
            val catalogue = mobilityCatalogue()
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            val before = viewModel(store = store, catalogue = catalogue, savedState = handle)
            val suggested = before.uiState.value.warmup!!.movements

            val restored = viewModel(
                store = store,
                catalogue = catalogue,
                savedState = handle.afterProcessDeath(),
            )

            assertEquals(suggested, restored.uiState.value.warmup!!.movements)
        }

    @Test
    fun `a card sent away stays away after a process death`() =
        runTest {
            val store = pushDayStore()
            val catalogue = mobilityCatalogue()
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            val before = viewModel(store = store, catalogue = catalogue, savedState = handle)
            before.onEvent(ActiveSessionEvent.MobilityDismissed(MobilityKind.COOLDOWN))
            before.onEvent(ActiveSessionEvent.MobilityExpanded(MobilityKind.WARMUP, expanded = false))

            val restored = viewModel(
                store = store,
                catalogue = catalogue,
                savedState = handle.afterProcessDeath(),
            )

            assertNull(restored.uiState.value.cooldown)
            assertTrue(!restored.uiState.value.warmup!!.isExpanded)
        }

    /** The push day's catalogue with muscles on it, and a mobility half to suggest from. */
    private fun mobilityCatalogue() =
        FakeExerciseRepository(
            exercises = listOf(
                BENCH.copy(mechanicType = MechanicType.COMPOUND, equipmentType = EquipmentType.BARBELL),
                INCLINE,
                FLY,
                PUSHDOWN,
            ),
            links = mapOf(
                BENCH.id to links(CHEST, listOf(SHOULDERS, TRICEPS)),
                INCLINE.id to links(CHEST),
                FLY.id to links(CHEST),
            ),
            mobility = MOBILITY_CATALOGUE,
        )

    @Test
    fun `a rename being typed comes back after process death`() =
        runTest {
            val store = pushDayStore()
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            val before = viewModel(store = store, savedState = handle)
            before.onEvent(ActiveSessionEvent.NameEditRequested)
            before.onEvent(ActiveSessionEvent.NameChanged("Push day, hea"))

            val state = viewModel(store = store, savedState = handle.afterProcessDeath()).uiState.value

            assertEquals("Push day, hea", state.nameDraft)
        }

    @Test
    fun `a correction typed over a logged set comes back after process death`() =
        runTest {
            val store = benchStore()
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            val before = viewModel(store = store, savedState = handle)
            before.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "97.5"))

            val restored = viewModel(store = store, savedState = handle.afterProcessDeath())

            assertEquals("97.5", restored.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight)
        }

    @Test
    fun `a correction comes back on a phone set to pounds too`() =
        runTest {
            val store = benchStore()
            val settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL))
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            val before = viewModel(store = store, settings = settings, savedState = handle)
            before.onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "215"))

            val restored =
                viewModel(store = store, settings = settings, savedState = handle.afterProcessDeath())

            assertEquals("215", restored.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight)
        }

    @Test
    fun `correcting the reps after a language change keeps the weight and distance logged`() =
        runTest {
            Locale.setDefault(Locale.FRANCE)
            val store = runStore(
                timedSet(id = 1L, setNumber = 1, duration = 1_800L).copy(weight = 60_123_456L, distance = 512_345L),
            )
            val viewModel = viewModel(store = store, catalogue = timedCatalogue(ExerciseType.ENDURANCE))
            viewModel.onEvent(ActiveSessionEvent.SetEditDurationChanged(BENCH_ROW, setId = 1L, text = "29:00"))
            assertEquals("60,12", viewModel.uiState.value.rowOf(BENCH_ROW).sets.single().entry.weight)

            Locale.setDefault(Locale.US)
            viewModel.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))

            assertEquals(60_123_456L, store.updated.single().weight)
            assertEquals(512_345L, store.updated.single().distance)
        }

    @Test
    fun `a set typed before a switch of units is exact after a language change too`() =
        runTest {
            Locale.setDefault(Locale.FRANCE)
            val settings = FakeUserPreferencesRepository()
            val store = pushDayStore()
            val viewModel = viewModel(store = store, settings = settings)
            viewModel.enter(weight = "100", reps = "5")
            settings.setUnitSystem(UnitSystem.IMPERIAL)

            Locale.setDefault(Locale.US)
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertEquals(100_000_000L, store.logged.single().weight)
        }

    @Test
    fun `a filled target is logged as the weight it names`() =
        runTest {
            val settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL))
            history.setPerformances(BENCH.id, PastPerformance(previousSets(80_000_000L to 6, 80_000_000L to 6)))
            val store = benchStore()
            val viewModel = viewModel(store = store, settings = settings)
            val target = viewModel.uiState.value.rowOf(BENCH_ROW).target?.weight

            viewModel.onEvent(ActiveSessionEvent.TargetFilled(BENCH_ROW))
            viewModel.onEvent(ActiveSessionEvent.SetLogged(BENCH_ROW))

            assertNotNull(target)
            assertEquals(target, store.logged.single().weight)
        }

    @Test
    fun `a correction restored after the units changed is converted to the new unit`() =
        runTest {
            val store = benchStore()
            val handle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID))
            viewModel(store = store, savedState = handle)
                .onEvent(ActiveSessionEvent.SetEditWeightChanged(BENCH_ROW, setId = 1L, text = "100"))

            val restored = viewModel(
                store = store,
                settings = FakeUserPreferencesRepository(UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
                savedState = handle.afterProcessDeath(),
            )

            assertEquals("220.46", restored.uiState.value.rowOf(BENCH_ROW).sets[0].entry.weight)
            restored.onEvent(ActiveSessionEvent.SetEditCommitted(BENCH_ROW, setId = 1L))
            assertEquals(100_000_000L, store.updated.single().weight)
        }

    /** The ViewModel for one workout, with its state already flowing. */
    private fun TestScope.viewModel(
        store: FakeActiveSessionStore = pushDayStore(),
        state: FakeSessionStateRepository = FakeSessionStateRepository(
            SessionState.Active(sessionId = ACTIVE_SESSION_ID, startedAt = STARTED_AT),
        ),
        drafts: FakeInProgressSessionRepository = this@ActiveSessionViewModelTest.drafts,
        catalogue: FakeExerciseRepository = this@ActiveSessionViewModelTest.catalogue,
        settings: FakeUserPreferencesRepository = this@ActiveSessionViewModelTest.settings,
        backgroundRest: RecordingBackgroundRestTimer = this@ActiveSessionViewModelTest.backgroundRest,
        idleSession: RecordingIdleSessionMonitor = this@ActiveSessionViewModelTest.idleSession,
        skipRequests: FakeRestSkipRequests = this@ActiveSessionViewModelTest.skipRequests,
        history: FakeProgressionRepository = this@ActiveSessionViewModelTest.history,
        savedState: SavedStateHandle = SavedStateHandle(mapOf("sessionId" to ACTIVE_SESSION_ID)),
    ): ActiveSessionViewModel {
        val lock = SessionLifecycleLock()
        val viewModel = ActiveSessionViewModel(
            savedStateHandle = savedState,
            sessionRepository = store,
            sessionStateRepository = state,
            inProgressSessionRepository = drafts,
            exerciseRepository = catalogue,
            userPreferencesRepository = settings,
            logSet = LogSetUseCase(store, state, clock),
            editSet = EditSetUseCase(store, state, clock),
            deleteSet = DeleteSetUseCase(store, state, clock),
            restoreSet = RestoreSetUseCase(store, state, clock),
            markSetCompleted = MarkSetCompletedUseCase(store, state, clock),
            addExercises = AddSessionExercisesUseCase(store, state, clock, lock),
            addPlannedSets = AddPlannedSetsUseCase(store, state, clock, lock),
            removeExercise = RemoveSessionExerciseUseCase(store, state, clock, lock),
            reorderExercises = ReorderSessionExercisesUseCase(store, state, clock, lock),
            swapExercise = SwapSessionExerciseUseCase(store, state, clock, lock),
            linkSuperset = LinkSupersetUseCase(store, state, clock, lock),
            unlinkSuperset = UnlinkSupersetUseCase(store, state, clock, lock),
            renameSession = RenameSessionUseCase(store),
            pauseSession = PauseSessionUseCase(store, state, clock, lock),
            resumeSession = ResumeSessionUseCase(store, state, clock, lock),
            finishSession = FinishSessionUseCase(store, state, drafts, clock, lock),
            discardSession = DiscardSessionUseCase(store, state, drafts, lock),
            nextLoad = NextLoadUseCase(history, catalogue, settings),
            suggestWarmup = SuggestWarmupUseCase(catalogue, settings),
            progressionHandoff = progressionHandoff,
            personalRecordRepository = personalRecords,
            backgroundRestTimer = backgroundRest,
            requestNotificationPermission = RequestNotificationPermissionUseCase(settings, notificationPermission),
            idleSessionMonitor = idleSession,
            restSkipRequests = skipRequests,
            clock = clock,
            timeSource = testScheduler.timeSource,
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.clocks.collect { }
        }
        return viewModel
    }

    private companion object {
        /** The `session_exercise` ids `pushDayStore` writes, in position order. */
        const val BENCH_ROW = 1L
        const val INCLINE_ROW = 2L
        const val FLY_ROW = 3L

        /** A `session_exercise` row of some earlier workout, which this screen never resolves. */
        const val PREVIOUS_ROW = 99L

        /** A session id no row has, as a link from outside the app can name. */
        const val MISSING_SESSION_ID = 999L

        /** A session that is on disk and over. */
        const val FINISHED_SESSION_ID = 3L

        const val WEEK_MILLIS = 7 * 24 * 60 * 60 * 1_000L

        const val LB_45 = 20_411_657L
        const val LB_100 = 45_359_237L

        /** Long enough for the debounced draft save to fire, short enough not to reach a tick. */
        val DRAFT_SETTLED = 500.milliseconds
    }
}
