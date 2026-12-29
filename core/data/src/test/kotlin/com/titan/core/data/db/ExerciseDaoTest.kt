package com.titan.core.data.db

import android.database.sqlite.SQLiteConstraintException
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseDaoTest : RoomTestBase() {

    private val dao by lazy { db.exerciseDao() }

    @Test
    fun `insert rejects a duplicate name plus equipment plus machine brand`() {
        runBlocking { dao.insert(exercise(name = "Leg Press", equipmentType = "MACHINE", machineBrand = "Cybex")) }
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { dao.insert(exercise(name = "Leg Press", equipmentType = "MACHINE", machineBrand = "Cybex")) }
        }
    }

    @Test
    fun `insert allows same name and equipment on a different machine brand`() =
        runBlocking {
            dao.insert(exercise(name = "Leg Press", equipmentType = "MACHINE", machineBrand = "Cybex"))
            val hammerStrengthId =
                dao.insert(exercise(name = "Leg Press", equipmentType = "MACHINE", machineBrand = "Hammer Strength"))
            assertEquals(2, dao.getAll().first().size)
            assertEquals("Hammer Strength", dao.getById(hammerStrengthId).first()?.machineBrand)
        }

    @Test
    fun `insert allows repeated name and equipment when machine brand is null`() =
        runBlocking {
            dao.insert(exercise(name = "Push Up", equipmentType = "BODYWEIGHT", machineBrand = null))
            dao.insert(exercise(name = "Push Up", equipmentType = "BODYWEIGHT", machineBrand = null))
            assertEquals(2, dao.getAll().first().size)
        }

    @Test
    fun `searchByPartialName matches a substring case-insensitively`() =
        runBlocking {
            dao.insert(exercise(name = "Incline Bench Press"))
            dao.insert(exercise(name = "Deadlift"))
            val hits = dao.searchByPartialName("bench").first()
            assertEquals(listOf("Incline Bench Press"), hits.map { it.name })
        }

    @Test
    fun `a muscle group link carries the group's icon`() =
        runBlocking {
            val exerciseId = dao.insert(exercise())
            val chest = db.muscleGroupDao()
                .insertAll(listOf(muscleGroup("CHEST", icon = "ic_chest")))
                .first()
            dao.addMuscleGroup(ExerciseMuscleGroupEntity(exerciseId, chest, isPrimary = true))

            val link = dao.getMuscleGroupLinks(exerciseId).first().single()
            assertEquals(chest, link.muscleGroupId)
            assertEquals("ic_chest", link.muscleGroupIcon)
        }

    @Test
    fun `removeMuscleGroup detaches the join row`() =
        runBlocking {
            val exerciseId = dao.insert(exercise())
            val chest = db.muscleGroupDao().insertAll(listOf(muscleGroup("CHEST"))).first()
            dao.addMuscleGroup(ExerciseMuscleGroupEntity(exerciseId, chest, isPrimary = true))
            dao.removeMuscleGroup(exerciseId, chest)
            assertTrue(dao.getMuscleGroupLinks(exerciseId).first().isEmpty())
        }

    @Test
    fun `removeTag detaches the join row`() =
        runBlocking {
            val exerciseId = dao.insert(exercise())
            val push = db.tagDao().insert(tag("PUSH"))
            dao.addTag(ExerciseTagEntity(exerciseId, push))
            dao.removeTag(exerciseId, push)
            assertTrue(dao.getTags(exerciseId).first().isEmpty())
        }
}
