package com.titan.core.data.db

import android.database.sqlite.SQLiteConstraintException
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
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
    fun `searchByPartialName takes a wildcard as the character it is`() =
        runBlocking {
            listOf("Squat", "Squat 80%", "Squat_pause", """Squat\bench""").forEach { dao.insert(exercise(name = it)) }

            suspend fun hits(query: String) = dao.searchByPartialName(query).first().map { it.name }

            assertEquals(listOf("Squat 80%"), hits("%"))
            assertEquals(listOf("Squat_pause"), hits("_"))
            assertEquals(emptyList<String>(), hits("S_uat"))
            assertEquals(listOf("""Squat\bench"""), hits("""\"""))
        }

    @Test
    fun `searchByPartialName finds accented letters in either case, by name`() =
        runBlocking {
            listOf("Élévation latérale", "Elevation", "ÉLÉVATION FRONTALE").forEach { dao.insert(exercise(name = it)) }

            suspend fun hits(query: String) = dao.searchByPartialName(query).first().map { it.name }

            assertEquals(listOf("ÉLÉVATION FRONTALE", "Élévation latérale"), hits("élévation"))
            assertEquals(listOf("Élévation latérale"), hits("LATÉRALE"))
        }

    @Test
    fun `searchByPartialName finds an accented letter written as one character or two`() =
        runBlocking {
            dao.insert(exercise(name = "D\u00E9velopp\u00E9"))
            dao.insert(exercise(name = "De\u0301veloppe\u0301 inclin\u00E9"))

            suspend fun hits(query: String) = dao.searchByPartialName(query).first().size

            assertEquals(2, hits("d\u00E9velopp\u00E9"))
            assertEquals(2, hits("DE\u0301VELOPPE\u0301"))
            assertEquals(0, hits("developpe"))
        }

    @Test
    fun `searchByPartialName finds nothing for a text longer than any name`() =
        runBlocking {
            dao.insert(exercise(name = "Squat"))

            assertEquals(emptyList<ExerciseEntity>(), dao.searchByPartialName("a".repeat(60_000)).first())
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
}
