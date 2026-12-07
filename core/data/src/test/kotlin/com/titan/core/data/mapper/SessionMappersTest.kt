package com.titan.core.data.mapper

import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.entity.TagEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.projection.ExerciseMuscleGroupLinkRow
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.SessionExercise
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.Tag
import com.titan.core.domain.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The mappers with no decisions to make: a field-for-field copy either survives a
 * round trip or a column has been added on one side only, which is the whole of
 * what these assert.
 */
class SessionMappersTest {

    @Test
    fun `session round trips every field`() {
        val session = WorkoutSession(
            id = 5,
            templateId = 2,
            name = "Push Day - Upper",
            completedAt = 1_700_000_100_000,
            isInProgress = false,
            lastActiveAt = 1_700_000_090_000,
            notes = "felt heavy",
            calories = 640,
            rating = 4,
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_100_000,
            caloriesSource = CalorieSource.ESTIMATE,
            heartRateAvg = 138,
            heartRateMax = 171,
            importedFromFile = true,
        )
        val mapper = SessionMapper()

        assertEquals("ESTIMATE", mapper.toEntity(session).caloriesSource)
        assertEquals(138, mapper.toEntity(session).heartRateAvg)
        assertEquals(171, mapper.toEntity(session).heartRateMax)
        assertEquals(true, mapper.toEntity(session).importedFromFile)
        assertEquals(session, mapper.toDomain(mapper.toEntity(session)))
    }

    @Test
    fun `calories with no source, or a source this build does not know, read back as unknown`() {
        // A row from before the marker, and one written by a newer build. Neither is an estimate.
        val mapper = SessionMapper()
        val row = WorkoutSessionEntity(calories = 640, lastActiveAt = 0, createdAt = 0, updatedAt = 0)

        assertNull(mapper.toDomain(row).caloriesSource)
        assertNull(mapper.toDomain(row.copy(caloriesSource = "WATCH")).caloriesSource)
        assertFalse(mapper.toDomain(row.copy(caloriesSource = "WATCH")).isCaloriesEstimate)
    }

    @Test
    fun `an unnamed session round trips as unnamed`() {
        // The null carries meaning of its own — see WorkoutSession.name — so a mapper
        // that defaulted it to "" would be losing a field, not normalising one.
        val session = WorkoutSession(
            id = 6,
            name = null,
            lastActiveAt = 1_700_000_000_000,
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_000_000,
        )
        val mapper = SessionMapper()

        assertNull(mapper.toEntity(session).name)
        assertEquals(session, mapper.toDomain(mapper.toEntity(session)))
    }

    @Test
    fun `session exercise round trips every field`() {
        val sessionExercise = SessionExercise(
            id = 9,
            sessionId = 5,
            exerciseId = 3,
            position = 2,
            supersetGroup = 1,
            templateExerciseId = 12,
            notes = "swapped for the safety bar",
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_000_001,
        )
        val mapper = SessionExerciseMapper()

        assertEquals(sessionExercise, mapper.toDomain(mapper.toEntity(sessionExercise)))
    }

    @Test
    fun `a standalone session exercise round trips outside any superset`() {
        // NULL is what "not part of a superset" is stored as, so a mapper that turned
        // it into a group id — or a group id into NULL — would silently regroup a
        // workout. See Supersets for what a group means.
        val sessionExercise = SessionExercise(
            id = 10,
            sessionId = 5,
            exerciseId = 3,
            position = 0,
            supersetGroup = null,
            createdAt = 1_700_000_000_000,
            updatedAt = 1_700_000_000_000,
        )
        val mapper = SessionExerciseMapper()

        assertNull(mapper.toEntity(sessionExercise).supersetGroup)
        assertEquals(sessionExercise, mapper.toDomain(mapper.toEntity(sessionExercise)))
    }

    @Test
    fun `session exercise drafts are numbered from the order they were given`() {
        val entities = SessionExerciseMapper().toEntities(
            sessionId = 5,
            drafts = listOf(
                SessionExerciseDraft(exerciseId = 7),
                SessionExerciseDraft(exerciseId = 3),
                SessionExerciseDraft(exerciseId = 9),
            ),
            createdAt = 1_700_000_000_000,
        )

        assertEquals(listOf(7L, 3L, 9L), entities.map { it.exerciseId })
        assertEquals(listOf(0, 1, 2), entities.map { it.position })
        assertEquals(listOf(5L, 5L, 5L), entities.map { it.sessionId })
    }

    @Test
    fun `a session exercise draft carries its grouping, its template link and its note`() {
        val entity = SessionExerciseMapper().toEntities(
            sessionId = 5,
            drafts = listOf(
                SessionExerciseDraft(
                    exerciseId = 7,
                    supersetGroup = 1,
                    templateExerciseId = 12,
                    notes = "swapped for the safety bar",
                ),
            ),
            createdAt = 1_700_000_000_000,
        ).single()

        assertEquals(1, entity.supersetGroup)
        assertEquals(12L, entity.templateExerciseId)
        assertEquals("swapped for the safety bar", entity.notes)
        // One reading stamped on both, because the row was created and last touched by
        // the same action — see SessionRepository.insertExercises.
        assertEquals(1_700_000_000_000, entity.createdAt)
        assertEquals(1_700_000_000_000, entity.updatedAt)
    }

    @Test
    fun `tag round trips every field`() {
        val tag = Tag(id = 4, name = "PUSH", color = "#FF0000", isSystem = true)
        val mapper = TagMapper()

        assertEquals(tag, mapper.toDomain(mapper.toEntity(tag)))
    }

    @Test
    fun `muscle group maps from its entity`() {
        val mapped = MuscleGroupLinkMapper().toDomain(MuscleGroupEntity(id = 6, name = "CHEST", icon = "chest"))

        assertEquals(MuscleGroup(id = 6, name = "CHEST", icon = "chest"), mapped)
    }

    @Test
    fun `a link carries the join row's primary flag`() {
        val mapper = MuscleGroupLinkMapper()
        val row = ExerciseMuscleGroupLinkRow(
            muscleGroupId = 6,
            muscleGroupName = "TRICEPS",
            muscleGroupIcon = null,
            isPrimary = false,
        )

        val link = mapper.toDomain(row)

        assertEquals(MuscleGroup(id = 6, name = "TRICEPS"), link.muscleGroup)
        assertFalse(link.isPrimary)
        assertTrue(mapper.toDomain(row.copy(isPrimary = true)).isPrimary)
    }

    @Test
    fun `a system tag stays a system tag through the entity`() {
        val mapper = TagMapper()
        val entity: TagEntity = mapper.toEntity(Tag(name = "SYSTEM", isSystem = true))

        assertTrue(entity.isSystem)
        assertTrue(mapper.toDomain(entity).isSystem)
    }
}
