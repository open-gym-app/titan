package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
}
