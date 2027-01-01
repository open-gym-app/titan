package com.titan.core.data.db

import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.best
import com.titan.core.domain.model.rankedFigure
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The reads that stop at the first row they need, against [ReferenceQueries], over random histories. */
class SeekingReadsReferenceTest : RoomTestBase() {

    private val random = Random(17)
    private val history by lazy { RandomHistory(db, random) }

    @Test
    fun `the last sets of an exercise are the reference's, however long ago they were`() =
        runBlocking {
            history.seed(sessions = 260)
            val rare = db.exerciseDao().insert(exercise("Rare"))
            val absent = db.exerciseDao().insert(exercise("Never done"))
            val oldest = db.rowsOf("SELECT id FROM workout_session ORDER BY created_at LIMIT 30").flatten()
            oldest.forEach { session ->
                val slot = db.sessionExerciseDao().insert(sessionExercise(session!!.toLong(), rare, position = 9))
                repeat(3) { number -> db.workoutSetDao().insert(history.set(slot, number + 1)) }
            }
            val open = db.workoutSessionDao().insert(session(isInProgress = true, createdAt = Long.MAX_VALUE / 2))
            (history.exerciseIds + rare + absent).forEachIndexed { position, exercise ->
                db.sessionExerciseDao().insert(sessionExercise(open, exercise, position))
            }

            var foundOutsideTheLatest = false
            (history.sessionIds.shuffled(random).take(60) + open).forEach { session ->
                val expected = db.rowsOf(ReferenceQueries.PREVIOUS_SETS, session)
                assertEquals(
                    expected.map { it.first() to it.last() },
                    db.workoutSetDao().getPreviousSetsForSession(session).first()
                        .map { it.set.id.toString() to it.exerciseId.toString() },
                )
                foundOutsideTheLatest = foundOutsideTheLatest || expected.any { it.last() == "$rare" }
            }
            assertTrue(foundOutsideTheLatest)

            repeat(300) {
                val exercise = (history.exerciseIds + rare + absent).random(random)
                val session = history.sessionIds.random(random)
                val limit = random.nextInt(1, 40)
                assertEquals(
                    db.rowsOf(ReferenceQueries.RECENT_SETS, exercise, session, limit).map { it.first() },
                    db.workoutSetDao().getRecentSetsByExercise(exercise, session, limit).first()
                        .map { it.id.toString() },
                )
            }
        }

    @Test
    fun `the headline records are the reference's, ties included`() =
        runBlocking {
            history.seed(sessions = 30)
            assertHeadlinesMatch()
            val sets = db.rowsOf("SELECT id FROM workout_set").flatten()
            repeat(200) {
                db.personalRecordDao().insert(randomRecord(sets.random(random)!!.toLong()))
                if (random.nextInt(3) == 0) {
                    db.openHelper.writableDatabase.execSQL(
                        "DELETE FROM personal_record WHERE id % 7 = ${random.nextInt(7)}",
                    )
                }
                assertHeadlinesMatch()
            }
        }

    @Test
    fun `the best record SQL picks is the one Kotlin picks, for every kind`() =
        runBlocking {
            history.seed(sessions = 30)
            val dao = db.personalRecordDao()
            val mapper = PersonalRecordMapper()
            val set = db.rowsOf("SELECT id FROM workout_set LIMIT 1").single().single()!!.toLong()
            repeat(600) { dao.insert(randomRecord(set)) }

            history.exerciseIds.forEach { exercise ->
                val records = dao.getByExercise(exercise).first().mapNotNull(mapper::toDomainOrNull)
                PrType.entries.forEach { type ->
                    assertEquals(
                        records.filter { it.type == type }.best()?.id,
                        dao.getBestByTypeOnce(exercise, type.name)?.id,
                    )
                }
            }
            val all = history.exerciseIds.flatMap { dao.getByExercise(it).first() }.mapNotNull(mapper::toDomainOrNull)
            dao.getRecordsPage(type = null, limit = 2_000, offset = 0).forEach { row ->
                val before = all
                    .filter { it.exerciseId == row.record.exerciseId && it.type.name == row.record.prType }
                    .sortedWith(compareBy(PersonalRecord::achievedAt, PersonalRecord::id))
                    .takeWhile { it.id != row.record.id }
                assertEquals(before.best()?.rankedFigure, row.previousValue)
            }
        }

    @Test
    fun `each template's last start is the reference's`() =
        runBlocking {
            history.seed(sessions = 60)
            val sql = db.openHelper.writableDatabase
            (1..4).forEach { sql.execSQL("INSERT INTO workout_template (id, name) VALUES ($it, 'T$it')") }
            repeat(100) {
                val template = listOf("NULL", "1", "2", "3").random(random)
                sql.execSQL("UPDATE workout_session SET template_id = $template WHERE id % 9 = ${random.nextInt(9)}")
                assertEquals(
                    db.rowsOf(ReferenceQueries.LAST_START_BY_TEMPLATE).associate { (id, start) -> id to start },
                    db.workoutSessionDao().getLastStartByTemplate().first()
                        .entries.associate { (id, start) -> "$id" to "$start" },
                )
            }
        }

    /** A record of any kind on [set], with few enough figures to tie and one in four missing. */
    private fun randomRecord(set: Long): PersonalRecordEntity {
        fun figure() = random.nextLong(1, 5).takeIf { random.nextInt(4) > 0 }
        return personalRecord(
            exerciseId = history.exerciseIds.random(random),
            workoutSetId = set,
            prType = PrType.entries.random(random).name,
            achievedAt = random.nextLong(4),
        ).copy(
            weight = figure(),
            reps = figure()?.toInt(),
            distance = figure(),
            duration = figure(),
            estimated1Rm = figure(),
        )
    }

    private suspend fun assertHeadlinesMatch() =
        assertEquals(
            db.rowsOf(ReferenceQueries.HEADLINES).map { it.first() },
            db.personalRecordDao().getHeadlineRecords().first().map { it.id.toString() },
        )
}
