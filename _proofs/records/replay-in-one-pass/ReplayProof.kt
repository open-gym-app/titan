// proof:target core/data
package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

/** `records/replay-in-one-pass` over random histories: the same deletes, the old way and the new. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class ReplayProof {

    private var written = 0

    @Test
    fun `a delete leaves the records replaying session by session leaves`() {
        repeat(25) { seed ->
            assertEquals("seed $seed", deleteAll(seed, inOnePass = false), deleteAll(seed, inOnePass = true))
        }
        assertTrue("the replays wrote only $written records", written > 100)
    }

    /** `personal_record` after each of the deletes [seed] draws. */
    private fun deleteAll(
        seed: Int,
        inOnePass: Boolean,
    ): List<List<List<String?>>> =
        withDatabase { db ->
            val random = Random(seed)
            val history = RandomHistory(db, random).apply { seed(sessions = 40) }
            history.exerciseIds.forEach { id ->
                db.openHelper.writableDatabase.execSQL(
                    "UPDATE exercise SET exercise_type = '${ExerciseType.entries.random(random)}' WHERE id = $id",
                )
            }
            val stack = HistoryImportStack(db, FakeUserPreferencesRepository(), Clock { 0 })
            val finished = db.rowsOf(
                "SELECT id FROM workout_session WHERE is_in_progress = 0 AND completed_at IS NOT NULL " +
                    "ORDER BY completed_at, created_at, id",
            ).map { checkNotNull(it.single()).toLong() }
            val detect = detection(stack, stack.sessions)
            finished.forEach { detect(it) }

            val deletions = SessionDeletionRepositoryImpl(db, WorkoutSetMapper())
            val delete = DeleteSessionUseCase(stack.sessions, deletions, detect, healthConnectSync = null)
            finished.shuffled(random).take(12).map { id ->
                val lastId = db.rowsOf("SELECT MAX(id) FROM personal_record").single().single()?.toLong() ?: 0
                if (inOnePass) delete(id).getOrThrow() else deleteOneByOne(db, stack, deletions, id)
                db.rowsOf("SELECT * FROM personal_record ORDER BY id").also { rows ->
                    written += rows.count { checkNotNull(it.first()).toLong() > lastId }
                }
            }
        }

    /** The delete as it was: every later session holding one of the exercises detected on its own. */
    private suspend fun deleteOneByOne(
        db: TitanDatabase,
        stack: HistoryImportStack,
        deletions: SessionDeletionRepositoryImpl,
        sessionId: Long,
    ) = deletions.atomically {
        val session = checkNotNull(stack.sessions.getById(sessionId).first())
        val from = checkNotNull(session.completedAt)
        val reach = deletions.getRecordTypes(sessionId).mapValues { (exerciseId, types) ->
            types.maxOf { deletions.getNextRecordFinish(exerciseId, it, after = from) ?: Long.MAX_VALUE }
        }
        deletions.delete(session)
        reach.entries.groupBy({ it.value }, { it.key }).forEach { (until, ids) ->
            val detect = detection(stack, OnlyExercises(stack.sessions, ids.toSet()))
            deletions.replayRecords(ids.toSet(), finishedFrom = from, finishedUntil = until) {
                db.rowsOf(
                    "SELECT id FROM workout_session WHERE is_in_progress = 0 AND completed_at >= $from " +
                        "AND completed_at <= $until ORDER BY completed_at, created_at, id",
                ).forEach { (later) -> detect(checkNotNull(later).toLong()) }
            }
        }
    }

    private fun detection(
        stack: HistoryImportStack,
        sessions: SessionRepository,
    ) = PrDetectionUseCase(sessions, stack.exercises, stack.records, FakeUserPreferencesRepository())

    /** The sessions of [delegate] as if they had performed only [exerciseIds]. */
    private class OnlyExercises(
        private val delegate: SessionRepository,
        private val exerciseIds: Set<Long>,
    ) : SessionRepository by delegate {

        override fun getExercises(sessionId: Long): Flow<List<SessionExercise>> =
            delegate.getExercises(sessionId).map { slots -> slots.filter { it.exerciseId in exerciseIds } }

        override fun getSetsForSession(sessionId: Long): Flow<List<WorkoutSet>> =
            delegate.getSetsForSession(sessionId).map { sets ->
                val slots = getExercises(sessionId).first().map { it.id }
                sets.filter { it.sessionExerciseId in slots }
            }
    }

    private fun <T> withDatabase(block: suspend (TitanDatabase) -> T): T {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            TitanDatabase::class.java,
        )
            .allowMainThreadQueries()
            .addCallback(TitanDatabase.foreignKeysCallback)
            .addCallback(TitanDatabase.singleRowProgressCallback)
            .addCallback(TitanDatabase.trainingRollupCallback)
            .build()
        return try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }
}
