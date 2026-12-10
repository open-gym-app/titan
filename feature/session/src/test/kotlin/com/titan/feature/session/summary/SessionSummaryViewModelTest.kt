package com.titan.feature.session.summary

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.StreakProtection
import com.titan.core.domain.model.StreakResult
import com.titan.core.domain.model.StreakState
import com.titan.core.domain.model.StreakUpdate
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.model.XpGrant
import com.titan.core.domain.stats.MuscleVolumeCalculator
import com.titan.core.domain.stats.SessionStatsCalculator
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.RecordSessionEffortUseCase
import com.titan.core.domain.usecase.RenameSessionUseCase
import com.titan.feature.session.SessionProgressionHandoff
import com.titan.feature.session.afterProcessDeath
import com.titan.feature.session.newsession.FakeSettings
import com.titan.feature.session.summary.component.CaloriesLabel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What the recap makes of a session on disk.
 *
 * The screen's own question — does it *draw* this state — is `SessionSummaryScreenTest`'s.
 * What is asserted here is that the figures are the ones the domain would compute, that a
 * record set in this session is told apart from one set in another, and that the two writes
 * land or fail the way the state says they did.
 *
 * The stats and muscle assertions are made against the calculators themselves rather than
 * against literals. That is the acceptance criterion stated as a test: "matches
 * `SessionStatsCalculator`'s output exactly" is a claim about two things agreeing, and a
 * hand-copied number would pass while they disagreed.
 *
 * Under Robolectric because the session id is read off the destination, and
 * `SavedStateHandle.toRoute` decodes through a real `Bundle` — the plain JVM stubs refuse to
 * write a `Long` into one. Reading the id the way the app does is worth an Android runtime.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SessionSummaryViewModelTest {

    private val catalogue = FakeSummaryCatalogue(
        exercises = listOf(BENCH, PUSHDOWN),
        links = CATALOGUE_LINKS,
    )
    private val templates = FakeTemplateWriteStore()

    /** What a finish left for the recap. Empty unless a test offers something. */
    private val progressionHandoff = SessionProgressionHandoff()

    /** The Health Connect queue, as the sessions it was asked to write. */
    private val healthConnectSyncs = mutableListOf<Long>()

    /** The same queue, as the deleted sessions it was asked to remove, by id and start. */
    private val healthConnectDeletes = mutableListOf<Pair<Long, Long>>()

    private val healthConnectQueue = object : HealthConnectSyncScheduler {
        override fun requestSync(sessionId: Long) {
            healthConnectSyncs += sessionId
        }

        override fun requestDelete(
            sessionId: Long,
            startedAt: Long,
            finishedAt: Long,
        ) {
            healthConnectDeletes += sessionId to startedAt
        }
    }

    @Before
    fun setUpMainDispatcher() {
        // `viewModelScope` dispatches on Main; unconfined so a launched write has run by the
        // time the call that started it returns.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDownMainDispatcher() = Dispatchers.resetMain()

    // ─── The figures ────────────────────────────────────────────────────────────────────

    @Test
    fun `the stats are the ones SessionStatsCalculator computes for the session`() =
        runTest {
            val sets = pushDaySets()
            val state = viewModel(sets = sets).uiState.value

            assertEquals(
                SessionStatsCalculator.calculate(sets, STARTED_AT, FINISHED_AT),
                state.stats,
            )
        }

    @Test
    fun `the window runs from the session's creation to the moment it was closed out`() =
        runTest {
            val state = viewModel(sets = pushDaySets()).uiState.value

            assertEquals(STARTED_AT, state.header?.startedAt)
            assertEquals(FINISHED_AT, state.header?.finishedAt)
        }

    @Test
    fun `a session never closed out is measured to when it was last running, not to now`() =
        runTest {
            // A recap whose duration ticked upwards while it was being read would be a static
            // screen with a live number on it.
            val state = viewModel(
                session = finishedSession(completedAt = null),
                sets = pushDaySets(),
            ).uiState.value

            assertEquals(FINISHED_AT, state.header?.finishedAt)
        }

    @Test
    fun `only completed sets count, matching every other figure in the app`() =
        runTest {
            val abandoned = workoutSet(
                id = NO_SUCH_SET,
                sessionExerciseId = 1,
                setNumber = 5,
                reps = 10,
                weight = 100_000_000,
                isCompleted = false,
            )
            val state = viewModel(sets = pushDaySets() + abandoned).uiState.value

            assertEquals(
                SessionStatsCalculator.calculate(pushDaySets(), STARTED_AT, FINISHED_AT).totalVolume,
                state.stats?.totalVolume,
            )
        }

    @Test
    fun `the muscle breakdown is MuscleVolumeCalculator's, scaled against the hardest worked`() =
        runTest {
            val sets = pushDaySets()
            val state = viewModel(sets = sets).uiState.value

            val expected = MuscleVolumeCalculator.volumeByMuscle(
                sets = sets,
                sessionExercises = pushDayExercises(),
                linksByExerciseId = CATALOGUE_LINKS,
            )
            assertEquals(expected.keys.toList(), state.muscles.map { it.muscle })
            assertEquals(expected.values.toList(), state.muscles.map { it.volume })
            // The top muscle is the one the rest are read against, so its bar is full.
            assertEquals(1f, state.muscles.first().share)
        }

    @Test
    fun `primary and secondary are split from the exercises that were actually performed`() =
        runTest {
            val state = viewModel(sets = pushDaySets()).uiState.value

            // The bench presses the chest and assists the triceps; the pushdown makes the triceps
            // a prime mover too, so it appears in the primary half rather than in both.
            assertEquals(listOf(CHEST, TRICEPS), state.primaryMuscles)
            assertTrue(state.secondaryMuscles.isEmpty())
        }

    @Test
    fun `a muscle nothing was completed for is on neither the diagram nor the bars`() =
        runTest {
            // A squat laid out and never performed. The attribution ignores it, so the diagram
            // must not light the quads up with no bar beside them.
            val state = viewModel(
                exercises = pushDayExercises() + sessionExercise(id = 3, exerciseId = 12, position = 2),
                sets = pushDaySets(),
            ).uiState.value

            assertFalse(state.muscles.any { it.muscle == QUADS })
            assertFalse(state.primaryMuscles.contains(QUADS))
            assertFalse(state.secondaryMuscles.contains(QUADS))
        }

    // ─── The breakdown ──────────────────────────────────────────────────────────────────

    @Test
    fun `the breakdown is in the order the exercises were performed, with their figures`() =
        runTest {
            val state = viewModel(sets = pushDaySets()).uiState.value

            assertEquals(listOf("Barbell bench press", "Triceps pushdown"), state.exercises.map { it.name })
            val bench = state.exercises.first()
            assertEquals(3, bench.setCount)
            assertEquals(5, bench.lowestReps)
            assertEquals(10, bench.highestReps)
            assertEquals(80_000_000L, bench.topWeight)
        }

    @Test
    fun `an exercise with no completed set is left out, as it is out of the stats`() =
        runTest {
            // The tile counts `exerciseBreakdown`, so a longer list than the tile would be the
            // screen contradicting itself.
            val state = viewModel(
                exercises = pushDayExercises() + sessionExercise(id = 3, exerciseId = 12, position = 2),
                sets = pushDaySets(),
            ).uiState.value

            assertEquals(state.stats?.exerciseBreakdown?.size, state.exercises.size)
        }

    @Test
    fun `an exercise deleted from the catalogue keeps its row and loses only its name`() =
        runTest {
            val state = viewModel(
                catalogue = FakeSummaryCatalogue(exercises = listOf(PUSHDOWN), links = CATALOGUE_LINKS),
                sets = pushDaySets(),
            ).uiState.value

            assertEquals(2, state.exercises.size)
            assertNull(state.exercises.first().name)
        }

    // ─── Records ────────────────────────────────────────────────────────────────────────

    @Test
    fun `a record set on one of this session's sets is reported`() =
        runTest {
            val state = viewModel(
                sets = pushDaySets(),
                records = listOf(record(exerciseId = BENCH.id, workoutSetId = 2)),
            ).uiState.value

            assertEquals(1, state.records.size)
            assertEquals("Barbell bench press", state.records.first().exerciseName)
            // And the row that set it is marked, so the card and the list agree.
            assertEquals(PrType.MAX_WEIGHT, state.exercises.first().record?.type)
        }

    @Test
    fun `every kind of record the session set is reported, and the row names the first`() =
        runTest {
            // A second 5 km that tied the first on distance and beat it on pace has set a
            // record, although the exercise's headline is still the first one's distance. And a
            // bench session that beat its weight and its volume has set two.
            val state = viewModel(
                sets = pushDaySets(),
                records = listOf(
                    record(exerciseId = BENCH.id, workoutSetId = 2, type = PrType.MAX_WEIGHT),
                    record(exerciseId = BENCH.id, workoutSetId = 3, type = PrType.MAX_VOLUME),
                ),
            ).uiState.value

            assertEquals(listOf(PrType.MAX_WEIGHT, PrType.MAX_VOLUME), state.records.map { it.record.type })
            assertEquals(PrType.MAX_WEIGHT, state.exercises.first().record?.type)
        }

    @Test
    fun `a record marks the row whose set beat it, not every row of that exercise`() =
        runTest {
            // `session_exercise` is unique on (session_id, position) and not on the exercise, so a
            // session that opened and closed on the bench is two rows of one movement — and only
            // one of them holds the set the record was read off.
            val state = viewModel(
                exercises = pushDayExercises() +
                    sessionExercise(id = 3, exerciseId = BENCH.id, position = 2),
                sets = pushDaySets() +
                    workoutSet(id = 6, sessionExerciseId = 3, setNumber = 1, reps = 8, weight = 65_000_000),
                records = listOf(record(exerciseId = BENCH.id, workoutSetId = 2)),
            ).uiState.value

            assertEquals(PrType.MAX_WEIGHT, state.exercises.first().record?.type)
            assertNull(state.exercises.last().record)
            // Still one record on the screen: it is one record, shown once in its own card.
            assertEquals(1, state.records.size)
        }

    @Test
    fun `a session that beat nothing has no records, which is the ordinary case`() =
        runTest {
            val state = viewModel(sets = pushDaySets()).uiState.value

            assertTrue(state.records.isEmpty())
        }

    // ─── The note ───────────────────────────────────────────────────────────────────────

    @Test
    fun `the note opens seeded with what is stored and saves what was typed`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(notes = "Felt strong"),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            )
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            assertEquals("Felt strong", viewModel.uiState.value.notesDraft)

            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong, bumped to 80"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            assertEquals("Felt strong, bumped to 80", store.stored(SESSION_ID)?.notes)
            // Closed on success, and drawn from the re-read rather than from a local copy.
            assertNull(viewModel.uiState.value.notesDraft)
        }

    @Test
    fun `an emptied note clears the column rather than storing whitespace`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(notes = "Felt strong"),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            )
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("   "))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            assertNull(store.stored(SESSION_ID)?.notes)
        }

    @Test
    fun `a note that could not be written leaves the field open with the text in it`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            ).apply { writeFailure = IllegalStateException("disk full") }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            val state = viewModel.uiState.value
            assertEquals("Felt strong", state.notesDraft)
            assertFalse(state.isSavingNotes)
            assertEquals(SessionSummaryMessage.NOTES_SAVE_FAILED, state.message)
        }

    @Test
    fun `a saved note queues the session's Health Connect record to be written again`() =
        runTest {
            // The note is the record's notes, and the recap is reached for finished sessions.
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
        }

    @Test
    fun `a note that could not be written queues nothing`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            ).apply { writeFailure = IllegalStateException("disk full") }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            assertTrue(healthConnectSyncs.isEmpty())
        }

    @Test
    fun `a rename from the recap queues the session's Health Connect record too`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NameChanged("Leg day"))
            viewModel.onEvent(SessionSummaryEvent.NameConfirmed)

            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
        }

    // ─── The effort ─────────────────────────────────────────────────────────────────────

    private fun effortStore(session: WorkoutSession = finishedSession()) =
        FakeSummarySessionStore(session = session, exercises = pushDayExercises(), sets = pushDaySets())

    @Test
    fun `a star is the rating, saved on the tap`() =
        runTest {
            val store = effortStore()
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.RatingChosen(4))

            assertEquals(4, store.stored(SESSION_ID)?.rating)
            assertEquals(4, viewModel.uiState.value.rating)
        }

    @Test
    fun `tapping the star that already is the rating takes it back`() =
        runTest {
            val store = effortStore(finishedSession().copy(rating = 4))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.RatingChosen(4))

            assertNull(store.stored(SESSION_ID)?.rating)
        }

    @Test
    fun `calories open on what is stored and save what was typed, leaving the rating alone`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, rating = 3))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            assertEquals("400", viewModel.uiState.value.caloriesDraft)

            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("520"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            assertEquals(520, store.stored(SESSION_ID)?.calories)
            assertEquals(3, store.stored(SESSION_ID)?.rating)
            assertNull(viewModel.uiState.value.caloriesDraft)
        }

    @Test
    fun `an estimate is labelled as one until the user types their own figure`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val viewModel = viewModel(store = store)
            assertEquals(CaloriesLabel.ESTIMATE, viewModel.uiState.value.caloriesLabel)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("520"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            assertEquals(CalorieSource.USER, store.stored(SESSION_ID)?.caloriesSource)
            assertEquals(520, viewModel.uiState.value.calories)
            assertNull(viewModel.uiState.value.caloriesLabel)
            // The new figure goes to Health Connect in place of the estimate.
            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
        }

    @Test
    fun `a figure of unknown origin is not labelled as an estimate`() =
        runTest {
            // Stored before the app kept track: it may be one the user typed.
            val viewModel = viewModel(store = effortStore(finishedSession().copy(calories = 400)))

            assertEquals(400, viewModel.uiState.value.calories)
            assertNull(viewModel.uiState.value.caloriesLabel)
        }

    @Test
    fun `a star alone asks Health Connect for nothing`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.RatingChosen(4))

            assertTrue(healthConnectSyncs.isEmpty())
            assertEquals(CaloriesLabel.ESTIMATE, viewModel.uiState.value.caloriesLabel)
        }

    @Test
    fun `a note saved while the calories are being written keeps the new figure`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val viewModel = viewModel(store = store)
            val gate = CompletableDeferred<Unit>()
            store.writeGate = gate

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("520"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)
            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)
            gate.complete(Unit)

            val stored = store.stored(SESSION_ID)
            assertEquals("Felt strong", stored?.notes)
            assertEquals(520, stored?.calories)
            assertEquals(CalorieSource.USER, stored?.caloriesSource)
            assertFalse(viewModel.uiState.value.isSavingEffort)
        }

    @Test
    fun `a watch's figure read when the recap opens replaces the estimate on screen`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val healthConnect = FakeSummaryHealthConnect().apply { caloriesRecords += watchCalories(512.0) }

            val viewModel = viewModel(store = store, historical = true, healthConnect = healthConnect)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(512, viewModel.uiState.value.calories)
            assertEquals(CaloriesLabel.HEALTH_CONNECT, viewModel.uiState.value.caloriesLabel)
            assertEquals(CalorieSource.HEALTH_CONNECT, store.stored(SESSION_ID)?.caloriesSource)
            // Rewritten, so the estimate's record leaves Health Connect.
            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
        }

    @Test
    fun `a figure the user typed is kept when the recap opens`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 450, caloriesSource = CalorieSource.USER))
            val healthConnect = FakeSummaryHealthConnect().apply { caloriesRecords += watchCalories(512.0) }

            val viewModel = viewModel(store = store, healthConnect = healthConnect)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(450, viewModel.uiState.value.calories)
            assertNull(viewModel.uiState.value.caloriesLabel)
            assertEquals(0, healthConnect.caloriesReads)
        }

    @Test
    fun `without Health Connect, or its permission, the estimate stays`() =
        runTest {
            val session = finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE)
            val missing = FakeSummaryHealthConnect(availability = HealthConnectAvailability.UNSUPPORTED)
            val refused = FakeSummaryHealthConnect(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_TOTAL_CALORIES_BURNED,
            )
            listOf(missing, refused).forEach { it.caloriesRecords += watchCalories(512.0) }

            listOf(missing, refused).forEach { healthConnect ->
                val viewModel = viewModel(store = effortStore(session), healthConnect = healthConnect)
                viewModel.onEvent(SessionSummaryEvent.ScreenShown)

                assertEquals(400, viewModel.uiState.value.calories)
                assertEquals(CaloriesLabel.ESTIMATE, viewModel.uiState.value.caloriesLabel)
                assertEquals(0, healthConnect.caloriesReads)
            }
        }

    @Test
    fun `a watch that syncs while the recap is open is read when the user comes back to it`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val healthConnect = FakeSummaryHealthConnect()
            val viewModel = viewModel(store = store, healthConnect = healthConnect)

            // Nothing is read until the screen starts.
            assertEquals(0, healthConnect.caloriesReads)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)
            assertEquals(1, healthConnect.caloriesReads)
            assertEquals(400, viewModel.uiState.value.calories)

            // The user switches to the watch's app, which syncs, and comes back.
            healthConnect.caloriesRecords += watchCalories(512.0)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(2, healthConnect.caloriesReads)
            assertEquals(512, viewModel.uiState.value.calories)
            assertEquals(CaloriesLabel.HEALTH_CONNECT, viewModel.uiState.value.caloriesLabel)
        }

    @Test
    fun `a calories field saved as it was opened keeps a watch's figure read while it was open`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val healthConnect = FakeSummaryHealthConnect()
            val viewModel = viewModel(store = store, healthConnect = healthConnect)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            assertEquals("400", viewModel.uiState.value.caloriesDraft)
            // The watch syncs while the field is open, and the recap reads it.
            healthConnect.caloriesRecords += watchCalories(512.0)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            assertEquals(512, store.stored(SESSION_ID)?.calories)
            assertEquals(CalorieSource.HEALTH_CONNECT, store.stored(SESSION_ID)?.caloriesSource)
            assertNull(viewModel.uiState.value.caloriesDraft)
        }

    @Test
    fun `a delete waits for a read of Health Connect still storing a watch's figure`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val healthConnect = FakeSummaryHealthConnect().apply { caloriesRecords += watchCalories(512.0) }
            val gate = CompletableDeferred<Unit>()
            healthConnect.readGate = gate
            val viewModel = viewModel(store = store, healthConnect = healthConnect)

            viewModel.onEvent(SessionSummaryEvent.ScreenShown)
            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)
            viewModel.onEvent(SessionSummaryEvent.DeleteConfirmed)

            assertEquals(SESSION_ID, store.stored(SESSION_ID)?.id)
            assertTrue(viewModel.uiState.value.isDeleting)

            gate.complete(Unit)

            // The figure was stored and its rewrite asked for before the row went, so the removal
            // the delete asks for is the last word on the session's records.
            assertNull(store.stored(SESSION_ID))
            assertTrue(viewModel.uiState.value.isDeleted)
            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
            assertEquals(listOf(SESSION_ID to STARTED_AT), healthConnectDeletes)
        }

    @Test
    fun `a watch's heart rate read when the recap opens is shown`() =
        runTest {
            val store = effortStore(finishedSession())
            val healthConnect = FakeSummaryHealthConnect().apply {
                heartRate = HealthConnectHeartRate(averageBpm = 142L, maxBpm = 171L)
            }
            val viewModel = viewModel(store = store, healthConnect = healthConnect)

            // Nothing until the screen starts: no row for a heart rate nobody has read.
            assertNull(viewModel.uiState.value.heartRateAvg)
            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(142, viewModel.uiState.value.heartRateAvg)
            assertEquals(171, viewModel.uiState.value.heartRateMax)
            assertEquals(142, store.stored(SESSION_ID)?.heartRateAvg)
            // Titan writes no heart rate, so nothing goes back to Health Connect for it.
            assertTrue(healthConnectSyncs.isEmpty())
        }

    @Test
    fun `a session with no heart rate recorded has none on screen`() =
        runTest {
            val healthConnect = FakeSummaryHealthConnect()
            val viewModel = viewModel(store = effortStore(finishedSession()), healthConnect = healthConnect)

            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(1, healthConnect.heartRateReads)
            assertNull(viewModel.uiState.value.heartRateAvg)
            assertNull(viewModel.uiState.value.heartRateMax)
        }

    @Test
    fun `refusing the heart rate leaves everything else as it was`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, caloriesSource = CalorieSource.ESTIMATE))
            val healthConnect = FakeSummaryHealthConnect(
                granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.READ_HEART_RATE,
            ).apply {
                caloriesRecords += watchCalories(512.0)
                heartRate = HealthConnectHeartRate(averageBpm = 142L, maxBpm = 171L)
            }
            val viewModel = viewModel(store = store, healthConnect = healthConnect)

            viewModel.onEvent(SessionSummaryEvent.ScreenShown)

            assertEquals(0, healthConnect.heartRateReads)
            assertNull(viewModel.uiState.value.heartRateAvg)
            assertEquals(512, viewModel.uiState.value.calories)
            assertEquals(CaloriesLabel.HEALTH_CONNECT, viewModel.uiState.value.caloriesLabel)
        }

    @Test
    fun `a heart rate stored before is shown from the row`() =
        runTest {
            val store = effortStore(finishedSession().copy(heartRateAvg = 138, heartRateMax = 165))
            val viewModel = viewModel(store = store, historical = true)

            assertEquals(138, viewModel.uiState.value.heartRateAvg)
            assertEquals(165, viewModel.uiState.value.heartRateMax)
        }

    /** Another app's figure over the whole of [finishedSession]'s span. */
    private fun watchCalories(kilocalories: Double): HealthConnectCaloriesRecord {
        val session = finishedSession()
        return HealthConnectCaloriesRecord(
            startedAt = session.createdAt,
            endedAt = checkNotNull(session.completedAt),
            kilocalories = kilocalories,
            origin = "com.watch",
            writtenByThisApp = false,
        )
    }

    @Test
    fun `an emptied calories field clears the figure`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged(" "))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            assertNull(store.stored(SESSION_ID)?.calories)
        }

    @Test
    fun `calories that are not a figure are never written, and the field stays open`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400))
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("61O"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            assertEquals(400, store.stored(SESSION_ID)?.calories)
            assertEquals("61O", viewModel.uiState.value.caloriesDraft)
        }

    @Test
    fun `a star tapped before the saved calories are read back cannot undo them`() =
        runTest {
            val store = effortStore(finishedSession().copy(calories = 400, rating = 3))
            val viewModel = viewModel(store = store)
            store.holdsReads = true

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("520"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)
            assertTrue(viewModel.uiState.value.isSavingEffort)

            viewModel.onEvent(SessionSummaryEvent.RatingChosen(5))
            assertEquals(520, store.stored(SESSION_ID)?.calories)
            assertEquals(3, store.stored(SESSION_ID)?.rating)

            store.releaseReads()
            assertFalse(viewModel.uiState.value.isSavingEffort)
            assertNull(viewModel.uiState.value.caloriesDraft)

            viewModel.onEvent(SessionSummaryEvent.RatingChosen(5))
            assertEquals(520, store.stored(SESSION_ID)?.calories)
            assertEquals(5, store.stored(SESSION_ID)?.rating)
        }

    @Test
    fun `an effort that could not be written says so and keeps the typed calories`() =
        runTest {
            val store = effortStore().apply { writeFailure = IllegalStateException("disk full") }
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.CaloriesEditRequested)
            viewModel.onEvent(SessionSummaryEvent.CaloriesChanged("520"))
            viewModel.onEvent(SessionSummaryEvent.CaloriesSaved)

            val state = viewModel.uiState.value
            assertEquals("520", state.caloriesDraft)
            assertFalse(state.isSavingEffort)
            assertEquals(SessionSummaryMessage.EFFORT_SAVE_FAILED, state.message)
        }

    // ─── Save as template ───────────────────────────────────────────────────────────────

    @Test
    fun `the template is the session's exercises in order, set for set as they were done`() =
        runTest {
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            val saved = templates.stored().single()
            assertEquals("Push Day · Upper", saved.name)
            assertEquals(
                listOf(
                    // The ramp is kept as a ramp. This used to come back as "3 × 10 × 80", which
                    // is a workout nobody did: the modal rep count against the heaviest load.
                    TemplateExerciseDraft(
                        exerciseId = BENCH.id,
                        sets = listOf(
                            PlannedSet(reps = 10, weight = 60_000_000),
                            PlannedSet(reps = 10, weight = 70_000_000),
                            PlannedSet(reps = 5, weight = 80_000_000),
                        ),
                    ),
                    TemplateExerciseDraft(
                        exerciseId = PUSHDOWN.id,
                        sets = listOf(
                            PlannedSet(reps = 12, weight = 30_000_000),
                            PlannedSet(reps = 12, weight = 25_000_000),
                        ),
                    ),
                ),
                templates.storedExercises(saved.id),
            )
        }

    @Test
    fun `a set's type is kept, so a warm-up saved as a template is still a warm-up`() =
        runTest {
            val viewModel = viewModel(
                sets = listOf(
                    workoutSet(id = 1, sessionExerciseId = 1, setNumber = 1, reps = 12, weight = 40_000_000)
                        .copy(setType = SetType.WARMUP),
                    workoutSet(id = 2, sessionExerciseId = 1, setNumber = 2, reps = 5, weight = 80_000_000),
                ),
            )

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            val saved = templates.stored().single()
            assertEquals(
                listOf(SetType.WARMUP, SetType.NORMAL),
                templates.storedExercises(saved.id).first().sets.map(PlannedSet::setType),
            )
        }

    @Test
    fun `the dialog opens on the session's own name`() =
        runTest {
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)

            assertEquals("Push Day · Upper", viewModel.uiState.value.templateName)
        }

    /**
     * Opening the dialog settles: it does not leave `uiState` re-emitting on its own.
     *
     * Written for #187, whose first hypothesis was a `combine` arm producing a new instance on
     * every pass so the recap's state never stopped moving once the dialog opened. It turned out
     * not to be that — the state settling here is exactly why the hunt moved to the dialog's own
     * layout, and `TitanDialog`'s doc has the rest of that story — but the hypothesis was
     * plausible enough to guard against on purpose rather than leave unverified.
     */
    @Test
    fun `opening the dialog does not leave the state re-emitting on its own`() =
        runTest {
            val viewModel = viewModel(sets = pushDaySets())
            val emissions = mutableListOf<SessionSummaryUiState>()
            val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.uiState.collect(emissions::add)
            }

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            val afterOpening = emissions.size

            // Nothing else touches the screen from here. A `combine` arm re-emitting on every
            // pass would keep this list growing long after the event that opened the dialog;
            // a settled state stops the moment nothing changed it.
            testScheduler.advanceUntilIdle()

            assertEquals(afterOpening, emissions.size)
            collector.cancel()
        }

    @Test
    fun `a name already in use is reported and the dialog stays up to fix it`() =
        runTest {
            templates.seed("Push Day · Upper")
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            val state = viewModel.uiState.value
            // Reported under the field rather than in the snackbar, which is where the name the user
            // has to change actually is.
            assertTrue(state.templateNameTaken)
            assertNull(state.message)
            // Still open, with the name still in it: the fix is a word, not the whole thing again.
            assertEquals("Push Day · Upper", state.templateName)
            assertEquals(1, templates.stored().size)
        }

    @Test
    fun `the category chosen in the dialog is what the template is saved with`() =
        runTest {
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.TemplateCategoryChanged(TemplateCategory.HYPERTROPHY))
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            assertEquals(TemplateCategory.HYPERTROPHY, templates.stored().single().category)
        }

    @Test
    fun `a template saved without being asked has no category, which is not GENERAL`() =
        runTest {
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            assertNull(templates.stored().single().category)
        }

    @Test
    fun `a template that could not be written closes the dialog and says so`() =
        runTest {
            templates.writeFailure = IllegalStateException("disk full")
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            val state = viewModel.uiState.value
            assertEquals(SessionSummaryMessage.TEMPLATE_SAVE_FAILED, state.message)
            // Nothing a second press would resolve, so the dialog goes rather than sitting there.
            assertNull(state.templateName)
        }

    @Test
    fun `dismissing the dialog mid-write cannot start a second, racing save`() =
        runTest {
            // The buttons go inert while the write is in flight, but a back press or a tap outside
            // reaches the dismiss whatever they look like. Clearing the in-flight flag on the way
            // out would re-arm the action: two templates, or a name the first write has just taken.
            val gate = CompletableDeferred<Unit>()
            templates.writeGate = gate
            val viewModel = viewModel(sets = pushDaySets())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateDismissed)

            assertTrue(viewModel.uiState.value.isSavingTemplate)

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)
            gate.complete(Unit)

            assertEquals(1, templates.stored().size)
            assertEquals(SessionSummaryMessage.TEMPLATE_SAVED, viewModel.uiState.value.message)
        }

    @Test
    fun `a session with nothing performed has no template to save`() =
        runTest {
            val viewModel = viewModel(sets = emptyList())

            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            viewModel.onEvent(SessionSummaryEvent.SaveAsTemplateConfirmed)

            assertFalse(viewModel.uiState.value.canSaveAsTemplate)
            assertTrue(templates.stored().isEmpty())
        }

    // ─── The modes, and the edges ───────────────────────────────────────────────────────

    @Test
    fun `the route argument decides which recap this is`() =
        runTest {
            assertEquals(
                SessionSummaryMode.JUST_FINISHED,
                viewModel(sets = pushDaySets()).uiState.value.mode,
            )
            assertEquals(
                SessionSummaryMode.HISTORICAL,
                viewModel(sets = pushDaySets(), historical = true).uiState.value.mode,
            )
        }

    @Test
    fun `the recap waits for the catalogue instead of drawing a session of deleted exercises`() =
        runTest {
            // The session's own read is the lighter of the two and routinely lands first. Treated
            // as loaded-but-empty, the catalogue would draw a whole recap of "Removed from your
            // library" with no muscles and no records, replaced a frame later.
            val state = viewModel(
                catalogue = FakeSummaryCatalogue(unread = true),
                sets = pushDaySets(),
            ).uiState.value

            assertTrue(state.isLoading)
            assertFalse(state.isMissing)
        }

    @Test
    fun `an id that resolves to nothing reads as missing, not as loading forever`() =
        runTest {
            val state = viewModel(store = FakeSummarySessionStore()).uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isMissing)
        }

    // ─── Naming ─────────────────────────────────────────────────────────────────────────

    @Test
    fun `the rename dialog opens on the name the session already has`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)

            assertEquals("Push Day · Upper", viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `renaming writes the name and closes the dialog`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NameChanged("Leg day"))
            viewModel.onEvent(SessionSummaryEvent.NameConfirmed)

            assertEquals("Leg day", viewModel.uiState.value.header?.name)
            assertNull(viewModel.uiState.value.nameDraft)
        }

    @Test
    fun `clearing the field takes the session back to unnamed`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NameChanged("  "))
            viewModel.onEvent(SessionSummaryEvent.NameConfirmed)

            assertNull(viewModel.uiState.value.header?.name)
        }

    @Test
    fun `a session logged months ago is renamed the same way as the one just finished`() =
        runTest {
            // No state check anywhere in this path: the recap is one screen with two modes, and what
            // the user can still do to a workout does not expire.
            val viewModel = viewModel(historical = true)

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NameChanged("Leg day"))
            viewModel.onEvent(SessionSummaryEvent.NameConfirmed)

            assertEquals("Leg day", viewModel.uiState.value.header?.name)
        }

    @Test
    fun `cancelling the dialog leaves the name alone`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(SessionSummaryEvent.NameEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NameChanged("Leg day"))
            viewModel.onEvent(SessionSummaryEvent.NameEditCancelled)

            assertNull(viewModel.uiState.value.nameDraft)
            assertEquals("Push Day · Upper", viewModel.uiState.value.header?.name)
        }

    /**
     * The ViewModel for one session, with its state already flowing.
     *
     * The id arrives the way it does in the app — decoded off the destination's arguments in
     * the `SavedStateHandle` — rather than as a constructor parameter, so a rename of the
     * route's field is a failure here rather than a blank screen at runtime.
     */
    // ─── What the finish earned (#111) ──────────────────────────────────────────────────

    @Test
    fun `collects the progression the finish left, and empties the slot`() =
        runTest {
            progressionHandoff.offer(progression())

            val state = viewModel(sets = pushDaySets()).uiState.value

            assertEquals(PROGRESSION_XP, state.celebration?.xpAwarded)
            // Taken, not read: a second collector — the same recap reopened from history —
            // must find nothing. See `SessionProgressionHandoff`.
            assertNull(progressionHandoff.take(SESSION_ID))
        }

    @Test
    fun `a historical recap collects nothing and leaves the slot alone`() =
        runTest {
            progressionHandoff.offer(progression())

            val state = viewModel(sets = pushDaySets(), historical = true).uiState.value

            assertNull(state.celebration)
            // Still there. Opening an old session on the way must not consume the value a
            // just-finished recap is on its way to read.
            assertEquals(SESSION_ID, progressionHandoff.take(SESSION_ID)?.sessionId)
        }

    @Test
    fun `a progression left by a different session is not celebrated here`() =
        runTest {
            progressionHandoff.offer(progression(sessionId = SESSION_ID + 1))

            val state = viewModel(sets = pushDaySets()).uiState.value

            assertNull(state.celebration)
        }

    @Test
    fun `the celebration survives a later store emission`() =
        runTest {
            progressionHandoff.offer(progression())
            val viewModel = viewModel(sets = pushDaySets())
            assertEquals(PROGRESSION_XP, viewModel.uiState.value.celebration?.xpAwarded)

            // A note write re-runs the state builder. The hand-off is empty by then, so a
            // celebration collected inside that builder would vanish here — which is the whole
            // reason it is collected once, in the ViewModel's own initialiser.
            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("felt good"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)

            assertEquals(PROGRESSION_XP, viewModel.uiState.value.celebration?.xpAwarded)
        }

    @Test
    fun `a cascade that moved nothing is no celebration rather than a zero`() =
        runTest {
            progressionHandoff.offer(SessionProgression(sessionId = SESSION_ID))

            val state = viewModel(sets = pushDaySets()).uiState.value

            // Absent, so the screen draws no section. `0 XP` under a heading that says "earned"
            // is the app telling a user who just trained that it did not count.
            assertNull(state.celebration)
        }

    // ─── Streak protection (#106) ───────────────────────────────────────────────────────

    @Test
    fun `a session that spent a protection reports what it saved and what is left`() =
        runTest {
            progressionHandoff.offer(progression().copy(streak = protectedStreak()))

            val state = viewModel(sets = pushDaySets()).uiState.value

            assertEquals(13, state.streakSave?.streakWeeks)
            assertEquals(0, state.streakSave?.protectionsRemaining)
        }

    @Test
    fun `an ordinary streak day reports no save`() =
        runTest {
            progressionHandoff.offer(
                progression().copy(
                    streak = StreakUpdate(
                        result = StreakResult.Incremented(13),
                        state = StreakState(currentStreak = 13, longestStreak = 13),
                    ),
                ),
            )

            val state = viewModel(sets = pushDaySets()).uiState.value

            assertNull(state.streakSave)
        }

    @Test
    fun `a streak that broke with nothing left to spend reports no save`() =
        runTest {
            progressionHandoff.offer(
                progression().copy(
                    streak = StreakUpdate(
                        result = StreakResult.Reset(newStreak = 0),
                        state = StreakState(
                            currentStreak = 0,
                            longestStreak = 12,
                            protection = StreakProtection(remaining = 0),
                        ),
                    ),
                ),
            )

            val state = viewModel(sets = pushDaySets()).uiState.value

            // The streak is genuinely gone, and a card about the protection mechanic is not how
            // the user should find that out.
            assertNull(state.streakSave)
        }

    @Test
    fun `a save is reported even when the session earned no points`() =
        runTest {
            // A re-entered cascade: the XP claim is spent, so nothing is paid — but the streak
            // step is not behind that claim and can still report a protected week.
            progressionHandoff.offer(
                SessionProgression(sessionId = SESSION_ID, streak = protectedStreak()),
            )

            val state = viewModel(sets = pushDaySets()).uiState.value

            assertNull(state.celebration)
            assertEquals(13, state.streakSave?.streakWeeks)
        }

    @Test
    fun `both halves of one progression survive the single take`() =
        runTest {
            progressionHandoff.offer(progression().copy(streak = protectedStreak()))

            val state = viewModel(sets = pushDaySets()).uiState.value

            // The hand-off is emptied by its first taker, so two independent reads would leave
            // whichever ran second with nothing.
            assertEquals(PROGRESSION_XP, state.celebration?.xpAwarded)
            assertEquals(13, state.streakSave?.streakWeeks)
        }

    /** A thirteen-week streak carried over a short week, with the month's protection spent on it. */
    private fun protectedStreak(): StreakUpdate =
        StreakUpdate(
            result = StreakResult.Protected(newStreak = 13, protectionsRemaining = 0),
            state = StreakState(
                currentStreak = 13,
                longestStreak = 13,
                protection = StreakProtection(remaining = 0),
            ),
        )

    /**
     * A finish worth [PROGRESSION_XP] points: twelve sets, the session itself, and one record.
     *
     * The awards carry a running total because that is how the store hands them back — each was
     * produced inside its own write — and the level the recap reports is the last one's.
     */
    private fun progression(sessionId: Long = SESSION_ID): SessionProgression {
        var total = 300L

        fun award(points: Int): XpAward {
            val before = XpCalculator.levelForTotalXp(total)
            total += points
            return XpAward(
                awarded = points,
                totalXp = total,
                previousLevel = before,
                level = XpCalculator.levelForTotalXp(total),
            )
        }

        return SessionProgression(
            sessionId = sessionId,
            xp = List(12) { XpGrant(XpEvent.SetLogged, award(XpCalculator.XP_PER_SET)) } +
                XpGrant(XpEvent.SessionFinished, award(XpCalculator.XP_PER_SESSION)) +
                XpGrant(XpEvent.PrBroken(PrType.MAX_WEIGHT), award(XpCalculator.XP_PER_PR)),
        )
    }

    // ─── Process death (#183) ───────────────────────────────────────────────────────────

    @Test
    fun `a note being typed comes back after process death`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            )
            val handle = SavedStateHandle(mapOf("sessionId" to SESSION_ID, "historical" to false))
            val before = viewModel(store = store, savedState = handle)
            before.onEvent(SessionSummaryEvent.NoteEditRequested)
            before.onEvent(SessionSummaryEvent.NoteChanged("Felt strong, next time"))

            val state = viewModel(store = store, savedState = handle.afterProcessDeath()).uiState.value

            assertEquals("Felt strong, next time", state.notesDraft)
        }

    @Test
    fun `the save-as-template dialog comes back with what was typed into it`() =
        runTest {
            val store = FakeSummarySessionStore(
                session = finishedSession(),
                exercises = pushDayExercises(),
                sets = pushDaySets(),
            )
            val handle = SavedStateHandle(mapOf("sessionId" to SESSION_ID, "historical" to false))
            val before = viewModel(store = store, savedState = handle)
            before.onEvent(SessionSummaryEvent.SaveAsTemplateRequested)
            before.onEvent(SessionSummaryEvent.TemplateNameChanged("Push da"))

            val state = viewModel(store = store, savedState = handle.afterProcessDeath()).uiState.value

            assertEquals("Push da", state.templateName)
        }

    // ─── Deleting the session ───────────────────────────────────────────────────────────

    @Test
    fun `the delete asks first and writes nothing`() =
        runTest {
            val store = FakeSummarySessionStore(finishedSession(), pushDayExercises(), pushDaySets())
            val viewModel = viewModel(store = store, historical = true)

            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)

            assertTrue(viewModel.uiState.value.isConfirmingDelete)
            assertEquals(SESSION_ID, store.stored(SESSION_ID)?.id)
        }

    @Test
    fun `confirming deletes the session, asks Health Connect to follow, and marks the screen to leave`() =
        runTest {
            val store = FakeSummarySessionStore(finishedSession(), pushDayExercises(), pushDaySets())
            val viewModel = viewModel(store = store)

            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)
            viewModel.onEvent(SessionSummaryEvent.DeleteConfirmed)

            val state = viewModel.uiState.value
            assertNull(store.stored(SESSION_ID))
            assertTrue(state.isDeleted)
            assertFalse(state.isConfirmingDelete)
            assertNull(state.message)
            assertEquals(listOf(SESSION_ID to STARTED_AT), healthConnectDeletes)
        }

    @Test
    fun `a delete waits for a note still being written, and its Health Connect write, before the row goes`() =
        runTest {
            val store = effortStore()
            val viewModel = viewModel(store = store)
            val gate = CompletableDeferred<Unit>()
            store.writeGate = gate

            viewModel.onEvent(SessionSummaryEvent.NoteEditRequested)
            viewModel.onEvent(SessionSummaryEvent.NoteChanged("Felt strong"))
            viewModel.onEvent(SessionSummaryEvent.NoteSaved)
            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)
            viewModel.onEvent(SessionSummaryEvent.DeleteConfirmed)

            assertEquals(SESSION_ID, store.stored(SESSION_ID)?.id)
            assertTrue(viewModel.uiState.value.isDeleting)

            gate.complete(Unit)

            assertNull(store.stored(SESSION_ID))
            assertTrue(viewModel.uiState.value.isDeleted)
            assertEquals(listOf(SESSION_ID), healthConnectSyncs)
            assertEquals(listOf(SESSION_ID to STARTED_AT), healthConnectDeletes)
        }

    @Test
    fun `a delete the store refuses keeps the session and says so`() =
        runTest {
            val store = FakeSummarySessionStore(finishedSession(), pushDayExercises(), pushDaySets())
            val deletions = FakeSummaryDeletions(store).apply { failure = IllegalStateException("disk full") }
            val viewModel = viewModel(store = store, deletions = deletions, historical = true)

            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)
            viewModel.onEvent(SessionSummaryEvent.DeleteConfirmed)

            val state = viewModel.uiState.value
            assertFalse(state.isDeleted)
            assertFalse(state.isConfirmingDelete)
            assertEquals(SessionSummaryMessage.DELETE_FAILED, state.message)
            assertEquals(SESSION_ID, store.stored(SESSION_ID)?.id)
        }

    @Test
    fun `an imported session is asked about as one`() =
        runTest {
            val viewModel = viewModel(
                session = finishedSession().copy(healthConnectId = "run-1"),
                exercises = emptyList(),
                sets = emptyList(),
                historical = true,
            )

            assertEquals(true, viewModel.uiState.value.header?.isImported)
        }

    @Test
    fun `dismissing writes nothing, and a confirm without the question does nothing`() =
        runTest {
            val store = FakeSummarySessionStore(finishedSession(), pushDayExercises(), pushDaySets())
            val viewModel = viewModel(store = store, historical = true)

            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)
            viewModel.onEvent(SessionSummaryEvent.DeleteDismissed)
            viewModel.onEvent(SessionSummaryEvent.DeleteConfirmed)

            assertFalse(viewModel.uiState.value.isConfirmingDelete)
            assertFalse(viewModel.uiState.value.isDeleted)
            assertEquals(SESSION_ID, store.stored(SESSION_ID)?.id)
        }

    @Test
    fun `a session that is not there cannot be asked about`() =
        runTest {
            val viewModel = viewModel(store = FakeSummarySessionStore(session = null), historical = true)

            viewModel.onEvent(SessionSummaryEvent.DeleteRequested)

            assertFalse(viewModel.uiState.value.isConfirmingDelete)
        }

    private fun TestScope.viewModel(
        session: WorkoutSession = finishedSession(),
        exercises: List<SessionExercise> = pushDayExercises(),
        sets: List<WorkoutSet> = pushDaySets(),
        store: FakeSummarySessionStore =
            FakeSummarySessionStore(session = session, exercises = exercises, sets = sets),
        catalogue: FakeSummaryCatalogue = this@SessionSummaryViewModelTest.catalogue,
        records: List<PersonalRecord> = emptyList(),
        historical: Boolean = false,
        savedState: SavedStateHandle =
            SavedStateHandle(mapOf("sessionId" to SESSION_ID, "historical" to historical)),
        deletions: FakeSummaryDeletions = FakeSummaryDeletions(store),
        healthConnect: FakeSummaryHealthConnect = FakeSummaryHealthConnect(),
    ): SessionSummaryViewModel {
        val recordStore = FakeRecordStore(bySession = mapOf(SESSION_ID to records))
        val viewModel = SessionSummaryViewModel(
            savedStateHandle = savedState,
            sessionRepository = store,
            exerciseRepository = catalogue,
            personalRecordRepository = recordStore,
            createTemplate = CreateTemplateUseCase(templates),
            renameSession = RenameSessionUseCase(store, healthConnectQueue),
            recordEffort = RecordSessionEffortUseCase(store, healthConnectQueue),
            progressionHandoff = progressionHandoff,
            healthConnectSync = healthConnectQueue,
            deleteSession = DeleteSessionUseCase(
                sessionRepository = store,
                deletions = deletions,
                detectPersonalRecords = PrDetectionUseCase(store, catalogue, recordStore, FakeSettings()),
                healthConnectSync = healthConnectQueue,
            ),
            readFromHealthConnect = ReadSessionFromHealthConnectUseCase(
                healthConnect = healthConnect,
                sessions = FakeSummaryHealthConnectSessions(store),
                healthConnectSync = healthConnectQueue,
            ),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
        return viewModel
    }

    private companion object {

        /** A set id nothing in the session carries. */
        const val NO_SUCH_SET = 999L

        /** What [progression] is worth: twelve sets, the session, and one record. */
        const val PROGRESSION_XP = 12 * XpCalculator.XP_PER_SET + XpCalculator.XP_PER_SESSION + XpCalculator.XP_PER_PR
    }
}

/** Bench press then triceps pushdown, in that order. */
private fun pushDayExercises() =
    listOf(
        sessionExercise(id = 1, exerciseId = BENCH.id, position = 0),
        sessionExercise(id = 2, exerciseId = PUSHDOWN.id, position = 1),
    )

/**
 * Three sets of bench and two of pushdowns.
 *
 * The bench's reps are `10, 10, 5` on purpose: the modal count is what a template takes as its
 * default, and a fixture where every set agrees could not tell the mode from the maximum.
 */
private fun pushDaySets() =
    listOf(
        workoutSet(id = 1, sessionExerciseId = 1, setNumber = 1, reps = 10, weight = 60_000_000),
        workoutSet(id = 2, sessionExerciseId = 1, setNumber = 2, reps = 10, weight = 70_000_000),
        workoutSet(id = 3, sessionExerciseId = 1, setNumber = 3, reps = 5, weight = 80_000_000),
        workoutSet(id = 4, sessionExerciseId = 2, setNumber = 1, reps = 12, weight = 30_000_000),
        workoutSet(id = 5, sessionExerciseId = 2, setNumber = 2, reps = 12, weight = 25_000_000),
    )
