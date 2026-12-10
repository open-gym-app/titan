package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.AchievementRow
import com.titan.core.domain.backup.model.DeletedHealthConnectSessionRow
import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.FoodSeenRow
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.MuscleGroupRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.QuestCompletionRow
import com.titan.core.domain.backup.model.TagRow
import com.titan.core.domain.backup.model.WorkoutSessionRow
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The four rules `BackupValidator` holds that are about a document's shape rather than a range or
 * a key: one session in progress, text a unique index can compare the way this check does, a
 * session's average heart rate no higher than its highest, and a session from one place only.
 *
 * Both were audit findings under #48 (#257). The SQLite half of the second one — that two such
 * names really do collide on insert — is `HostileBackupTest`'s, over a real database.
 */
class BackupValidatorShapeTest {

    @Test
    fun `the fixture holds exactly one session in progress`() {
        assertTrue(sampleDocument().workoutSession.count { it.isInProgress } == 1)
        assertNull(BackupValidator.validate(sampleDocument()))
    }

    @Test
    fun `no session in progress is fine`() {
        val document = sampleDocument().let { doc ->
            doc.copy(workoutSession = doc.workoutSession.map { it.copy(isInProgress = false) })
        }

        assertNull(BackupValidator.validate(document))
    }

    @Test
    fun `a second session in progress is refused`() {
        val document = sampleDocument().let { it.copy(workoutSession = it.workoutSession + secondLiveSession()) }

        val violation = assertViolation(document)

        assertTrue(violation.reason, violation.reason.contains("2 sessions in progress"))
        assertTrue(violation.reason, violation.reason.contains("ids 2 and 3"))
    }

    @Test
    fun `an unpaired high surrogate in a muscle group name is refused`() {
        val document = sampleDocument().copy(muscleGroup = listOf(MuscleGroupRow(id = 1, name = "CHEST\uD800")))

        val violation = assertViolation(withoutCatalogueLinks(document))

        assertTrue(violation.reason, violation.reason.contains("muscle_group.name of row 1"))
    }

    /** The pair the audit described: distinct here, one string once SQLite has encoded them. */
    @Test
    fun `two tag names that differ only after a lone surrogate are refused`() {
        val document = sampleDocument().copy(
            tag = listOf(TagRow(id = 1, name = "\uD800A"), TagRow(id = 2, name = "\uD800с")),
        )

        val violation = assertViolation(document)

        assertTrue(violation.reason, violation.reason.contains("tag.name of row 1"))
        assertTrue(violation.reason, violation.reason.contains("unpaired surrogate"))
    }

    @Test
    fun `an unpaired low surrogate is refused as well`() {
        val document = sampleDocument().copy(
            tag = listOf(TagRow(id = 1, name = "PUSH"), TagRow(id = 2, name = "fav\uDC00ourites")),
        )

        assertTrue(assertViolation(document).reason.contains("tag.name of row 2"))
    }

    @Test
    fun `every text key is checked, the nullable ones included`() {
        val sample = sampleDocument()
        val cases = mapOf(
            "exercise.name" to sample.withFirstExercise { it.copy(name = "Bench\uD83D") },
            "exercise.equipment_type" to sample.withFirstExercise { it.copy(equipmentType = "\uDE00") },
            "exercise.machine_brand" to sample.withFirstExercise { it.copy(machineBrand = "Hammer\uD800") },
            "achievement.achievement_id" to sample.copy(
                achievement = listOf(AchievementRow(achievementId = "first\uD800", unlockedAt = 1)),
            ),
            "quest_completion.quest_id" to sample.copy(
                questCompletion = listOf(QuestCompletionRow(questId = "\uDBFF", periodStart = 1, completedAt = 1)),
            ),
            "food_seen.collectible_id" to sample.copy(
                foodSeen = listOf(FoodSeenRow(collectibleId = "steak\uD800", seenUpTo = 5)),
            ),
            "pet_unlock.key" to sample.copy(
                petUnlock = listOf(PetUnlockRow(key = "sauna\uD800", unlockedAt = 5)),
            ),
            "pet_loadout.slot" to sample.copy(
                petLoadout = listOf(PetLoadoutRow(petId = 1, slot = "head\uD800", gear = "iron_helm")),
            ),
            "deleted_health_connect_session.health_connect_id" to sample.copy(
                deletedHealthConnectSession = listOf(DeletedHealthConnectSessionRow("run\uDC00", startedAt = 5)),
            ),
        )

        cases.forEach { (column, document) ->
            val violation = assertViolation(document)
            assertTrue("$column: ${violation.reason}", violation.reason.contains(column))
        }
    }

    /** A real pair is one character, and an emoji in a name is a name. */
    @Test
    fun `a surrogate pair is well formed`() {
        val document = sampleDocument().copy(
            tag = listOf(TagRow(id = 1, name = "PUSH 💪"), TagRow(id = 2, name = "🏋")),
        )

        assertNull(BackupValidator.validate(document))
    }

    /** Text no index covers cannot collide, so the rule does not reach it: a record is not refused for it. */
    @Test
    fun `a lone surrogate in a session name is not refused`() {
        val document = sampleDocument().let { doc ->
            doc.copy(workoutSession = doc.workoutSession.map { it.copy(name = "Push\uD800") })
        }

        assertNull(BackupValidator.validate(document))
    }

    @Test
    fun `a session whose average heart rate is above its highest is refused`() {
        val document = sampleDocument().let { doc ->
            doc.copy(workoutSession = doc.workoutSession.map { it.copy(heartRateAvg = 172, heartRateMax = 171) })
        }

        val violation = assertViolation(document)

        assertTrue(violation.reason, violation.reason.contains("heart_rate_avg of 172"))
        assertTrue(violation.reason, violation.reason.contains("heart_rate_max of 171"))
    }

    @Test
    fun `an average equal to the highest, or either alone, is fine`() {
        listOf(171 to 171, 138 to null, null to 171).forEach { (average, max) ->
            val document = sampleDocument().let { doc ->
                doc.copy(
                    workoutSession = doc.workoutSession.map { it.copy(heartRateAvg = average, heartRateMax = max) },
                )
            }

            assertNull("$average / $max", BackupValidator.validate(document))
        }
    }

    @Test
    fun `a session imported from a file and from Health Connect at once is refused`() {
        val document = sampleDocument().let { doc ->
            doc.copy(
                workoutSession = doc.workoutSession.map {
                    if (it.id == 1L) it.copy(importedFromFile = true, healthConnectId = "hc-1") else it
                },
            )
        }

        val violation = assertViolation(document)

        assertTrue(violation.reason, violation.reason.contains("workout_session 1 has imported_from_file set"))
    }

    @Test
    fun `a session from a file, or from Health Connect, alone is fine`() {
        listOf(true to null, false to "hc-1").forEach { (fromFile, recordId) ->
            val document = sampleDocument().let { doc ->
                doc.copy(
                    workoutSession = doc.workoutSession.map {
                        if (it.id == 1L) it.copy(importedFromFile = fromFile, healthConnectId = recordId) else it
                    },
                )
            }

            assertNull("$fromFile / $recordId", BackupValidator.validate(document))
        }
    }

    private fun ExportDocument.withFirstExercise(edit: (ExerciseRow) -> ExerciseRow) =
        copy(exercise = exercise.mapIndexed { index, row -> if (index == 0) edit(row) else row })

    private fun secondLiveSession() =
        WorkoutSessionRow(id = 3, lastActiveAt = 5_000, createdAt = 5_000, updatedAt = 5_000)

    /** The fixture's muscle links name group 2, which a one-group catalogue does not hold. */
    private fun withoutCatalogueLinks(document: ExportDocument) =
        document.copy(exerciseMuscleGroup = document.exerciseMuscleGroup.filter { it.muscleGroupId == 1L })

    private fun assertViolation(document: ExportDocument): ImportError.ConstraintViolation {
        val violation = BackupValidator.validate(document)
        assertNotNull("expected the document to be refused", violation)
        return violation!!
    }
}
