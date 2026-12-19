package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reference/catalog tables: muscle_group, tag, workout_template, template_exercise, body_measurement. */
class CatalogDaoTest : RoomTestBase() {

    @Test
    fun `insertAll ignores duplicate names and lists ordered by name`() =
        runBlocking {
            val dao = db.muscleGroupDao()
            dao.insertAll(listOf(muscleGroup("QUADRICEPS"), muscleGroup("LATS")))
            dao.insertAll(listOf(muscleGroup("LATS")))
            val names = dao.getAll().first().map { it.name }
            assertEquals(listOf("LATS", "QUADRICEPS"), names)
        }

    @Test
    fun `getSystemTags returns only system tags`() =
        runBlocking {
            val dao = db.tagDao()
            dao.insert(tag("PUSH", isSystem = true))
            dao.insert(tag("Favourites", isSystem = false))
            assertEquals(listOf("PUSH"), dao.getSystemTags().first().map { it.name })
        }

    @Test
    fun `deleteCustom removes a custom tag but leaves system tags`() =
        runBlocking {
            val dao = db.tagDao()
            val systemId = dao.insert(tag("PULL", isSystem = true))
            val customId = dao.insert(tag("Mine", isSystem = false))
            dao.deleteCustom(customId)
            dao.deleteCustom(systemId)
            assertEquals(listOf("PULL"), dao.getAll().first().map { it.name })
        }

    @Test
    fun `template exercises are ordered by position`() =
        runBlocking {
            val dao = db.workoutTemplateDao()
            val templateId = dao.insert(template())
            val exerciseId = db.exerciseDao().insert(exercise())
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 2))
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 0))
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 1))
            val positions = dao.getExercises(templateId).first().map { it.exercise.position }
            assertEquals(listOf(0, 1, 2), positions)
        }

    @Test
    fun `a template's superset grouping survives the round trip`() =
        runBlocking {
            val dao = db.workoutTemplateDao()
            val templateId = dao.insert(template())
            val exerciseId = db.exerciseDao().insert(exercise())
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 0))
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 1, supersetGroup = 0))
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 2, supersetGroup = 0))

            assertEquals(
                listOf(null, 0, 0),
                dao.getExercises(templateId).first().map { it.exercise.supersetGroup },
            )
        }

    @Test
    fun `a template's category survives the round trip, and no duration is stored beside it`() =
        runBlocking {
            val dao = db.workoutTemplateDao()
            val templateId = dao.insert(template(category = "HYPERTROPHY"))

            val stored = requireNotNull(dao.getById(templateId).first())

            assertEquals("HYPERTROPHY", stored.category)
            assertEquals(
                listOf("category", "icon", "id", "name"),
                db.query("SELECT * FROM workout_template LIMIT 0", emptyArray<Any?>())
                    .use { it.columnNames.sorted() },
            )
        }

    @Test
    fun `deleting a template cascades to its template_exercise rows`() =
        runBlocking {
            val dao = db.workoutTemplateDao()
            val templateId = dao.insert(template())
            val exerciseId = db.exerciseDao().insert(exercise())
            dao.insertExercise(templateExercise(templateId, exerciseId, position = 0))
            dao.delete(templateId)
            assertTrue(dao.getExercises(templateId).first().isEmpty())
        }

    @Test
    fun `body measurements are listed newest first and latest returns the newest`() =
        runBlocking {
            val dao = db.bodyMeasurementDao()
            dao.insert(bodyMeasurement(weight = 80_000_000, createdAt = 100))
            dao.insert(bodyMeasurement(weight = 79_500_000, createdAt = 300))
            dao.insert(bodyMeasurement(weight = 79_800_000, createdAt = 200))
            assertEquals(listOf(300L, 200L, 100L), dao.getAll().first().map { it.createdAt })
            assertEquals(300L, dao.getLatest().first()?.createdAt)
        }

    @Test
    fun `getLatest is null when empty`() =
        runBlocking {
            assertNull(db.bodyMeasurementDao().getLatest().first())
        }

    @Test
    fun `every measurement column round-trips through the table`() =
        runBlocking {
            val dao = db.bodyMeasurementDao()
            val id = dao.insert(
                bodyMeasurement(
                    weight = 79_800_000,
                    chest = 1_040,
                    waist = 820,
                    arm = 385,
                    thigh = 610,
                    bodyFat = 155,
                    notes = "morning, fasted",
                    createdAt = 100,
                ),
            )

            assertEquals(
                bodyMeasurement(
                    weight = 79_800_000,
                    chest = 1_040,
                    waist = 820,
                    arm = 385,
                    thigh = 610,
                    bodyFat = 155,
                    notes = "morning, fasted",
                    createdAt = 100,
                ).copy(id = id),
                dao.getLatest().first(),
            )
        }

    @Test
    fun `an entry can record a single measurement, weight or not`() =
        runBlocking {
            val dao = db.bodyMeasurementDao()
            dao.insert(bodyMeasurement(weight = 80_000_000, createdAt = 100))
            dao.insert(bodyMeasurement(weight = null, waist = 820, createdAt = 200))

            val stored = dao.getAll().first()
            assertEquals(listOf(null, 80_000_000L), stored.map { it.weight })
            assertEquals(listOf(820, null), stored.map { it.waist })
        }

    @Test
    fun `updating an entry clears the measurements it no longer carries`() =
        runBlocking {
            val dao = db.bodyMeasurementDao()
            val id = dao.insert(bodyMeasurement(weight = 80_000_000, waist = 820, createdAt = 100))

            dao.update(bodyMeasurement(weight = 80_000_000, waist = null, createdAt = 100).copy(id = id))

            assertNull(dao.getLatest().first()?.waist)
        }

    @Test
    fun `deleting an entry removes it`() =
        runBlocking {
            val dao = db.bodyMeasurementDao()
            val id = dao.insert(bodyMeasurement(createdAt = 100))

            dao.delete(id)

            assertTrue(dao.getAll().first().isEmpty())
        }
}
