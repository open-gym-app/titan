package com.titan.core.data.db

import com.titan.core.data.mapper.SessionExerciseMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.SessionRepositoryImpl
import com.titan.core.domain.fake.headings
import com.titan.core.domain.model.SessionHeading
import com.titan.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** The bounded session reads against the same answers folded from every session, over random histories. */
class HomeSessionsReferenceTest : RoomTestBase() {

    private val random = Random(13)
    private val sessions by lazy {
        SessionRepositoryImpl(db, SessionMapper(), SessionExerciseMapper(), WorkoutSetMapper())
    }

    @Test
    fun `the bounded reads say what the whole history says`() =
        runBlocking {
            val sql = db.openHelper.writableDatabase
            (1..4).forEach { id ->
                sql.execSQL(
                    "INSERT INTO workout_template (id, name) VALUES ($id, 'Template $id')",
                )
            }
            assertMatches()

            repeat(120) {
                val startedAt = random.nextLong(40)
                val inProgress = random.nextInt(4) == 0
                val id = db.workoutSessionDao().insert(
                    session(
                        isInProgress = inProgress,
                        createdAt = startedAt,
                        completedAt = (startedAt + 1).takeUnless { inProgress },
                    ),
                )
                if (random.nextInt(3) > 0) {
                    sql.execSQL(
                        "UPDATE workout_session SET template_id = " +
                            "(SELECT id FROM workout_template WHERE id >= ${random.nextInt(1, 5)} LIMIT 1) WHERE id = $id",
                    )
                }
                if (random.nextInt(5) == 0) sql.execSQL("DELETE FROM workout_session WHERE id <= ${id - 6}")
                if (random.nextInt(60) == 0) sql.execSQL("DELETE FROM workout_template WHERE id = 1")
                assertMatches()
            }
        }

    private suspend fun assertMatches() {
        val all = sessions.getAll().first()
        val from = random.nextLong(42)

        assertEquals(
            all.filter { it.createdAt >= from }.toSet(),
            sessions.getStartedSince(from).first().toSet(),
        )
        assertEquals(all.any { !it.isInProgress }, sessions.hasClosedSession().first())
        assertEquals(
            all.filter { it.templateId != null }
                .groupBy({ checkNotNull(it.templateId) }, WorkoutSession::createdAt)
                .mapValues { (_, starts) -> starts.max() },
            sessions.getLastStartByTemplate().first(),
        )
        assertClosedMatch(all.filterNot(WorkoutSession::isInProgress), from)
    }

    private suspend fun assertClosedMatch(
        closed: List<WorkoutSession>,
        from: Long,
    ) {
        val before = random.nextLong(from, 43)
        val rank = random.nextInt(1, 130)

        assertEquals(closed.size, sessions.countClosed().first())
        assertEquals(
            closed.map(WorkoutSession::createdAt).sortedDescending().getOrNull(rank - 1),
            sessions.getClosedStart(rank).first(),
        )
        assertEquals(closed.headings(from, before), sessions.getHeadings(from, before).first())
        assertEquals(closed.map(WorkoutSession::id), sessions.getHeadings(0, 43).first().map(SessionHeading::id))
    }
}
