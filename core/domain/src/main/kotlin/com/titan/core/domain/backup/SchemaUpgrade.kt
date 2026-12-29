package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.PetBackdropRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.UnlockDropRow
import com.titan.core.domain.gamification.Drops
import com.titan.core.domain.gamification.VersionTwoMilestones
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.PetStage

/** The up-converters that let a file written at an older `schema_version` restore on this build. */
internal object SchemaUpgrade {

    /** The versions below the current one that [toCurrent] carries forward. */
    val READABLE_OLDER_VERSIONS: Set<Int> = setOf(1, 2, VERSION_THREE)

    /** The version the life simulation wrote, before the titan's evolution. */
    private const val VERSION_THREE = 3

    /** The loadout slot a version 2 file stores a titan's home in. */
    private const val VERSION_TWO_HOME_SLOT = "home"

    /** Version 2's loadout slots that version 3 renames, to the body slot each moves to. */
    private val VERSION_TWO_SLOTS: Map<String, GearSlot> = mapOf("face" to GearSlot.EYES, "chest" to GearSlot.NECK)

    /**
     * [document] as this build's version would have written it, one version at a time.
     *
     * @throws IllegalArgumentException for a version this build cannot read.
     */
    fun toCurrent(document: ExportDocument): ExportDocument =
        when (document.schemaVersion) {
            ExportDocument.SCHEMA_VERSION -> document
            VERSION_THREE -> fromThree(document)
            2 -> fromThree(fromTwo(document))
            1 -> fromThree(fromTwo(fromOne(document)))
            else -> throw IllegalArgumentException("no up-converter from version ${document.schemaVersion}")
        }

    private fun fromOne(document: ExportDocument): ExportDocument =
        document.copy(
            schemaVersion = 2,
            workoutSession = document.workoutSession.map { session ->
                if (session.isInProgress || session.calories != null || session.healthConnectId != null) {
                    session
                } else {
                    session.copy(caloriesSource = CalorieSource.USER.name)
                }
            },
            exercise = document.exercise.map { it.copy(workoutActivity = VersionOneSeedActivities.of(it)?.name) },
            sessionPetClaim = document.workoutSession
                .filter { !it.isInProgress && it.healthConnectId == null }
                .map { SessionPetClaimRow(sessionId = it.id) },
            pet = emptyList(),
            petState = emptyList(),
            petLoadout = emptyList(),
            petFeed = emptyList(),
            foodSeen = emptyList(),
            petUnlock = milestonesEarned(document),
            petBackdrop = emptyList(),
            unlockDrop = emptyList(),
            deletedHealthConnectSession = emptyList(),
        )

    private fun fromTwo(document: ExportDocument): ExportDocument =
        document.copy(
            schemaVersion = VERSION_THREE,
            petState = document.petState.map { it.copy(updatedAt = it.updatedAt.saturatingIncrement()) },
            petLoadout = bodySlots(document.petLoadout.filter { it.slot != VERSION_TWO_HOME_SLOT }),
            petBackdrop = document.petLoadout
                .filter { it.slot == VERSION_TWO_HOME_SLOT }
                .map { PetBackdropRow(petId = it.petId, habitat = it.gear) },
            unlockDrop = claimedMilestones(document),
            petUnlock = document.petUnlock.map { it.copy(origin = null, seenAt = it.unlockedAt) },
        )

    /** Version 2's [loadout] on version 3's body slots. */
    private fun bodySlots(loadout: List<PetLoadoutRow>): List<PetLoadoutRow> {
        val kept = loadout.filter { it.slot !in VERSION_TWO_SLOTS }
        val taken = kept.mapTo(mutableSetOf()) { it.petId to it.slot }
        val moved = loadout
            .filter { it.slot in VERSION_TWO_SLOTS }
            .map { it.copy(slot = VERSION_TWO_SLOTS.getValue(it.slot).key) }
            .filter { taken.add(it.petId to it.slot) }
        return kept + moved
    }

    /** A claim, dropping nothing and seen, for every level-up and achievement [document] holds. */
    private fun claimedMilestones(document: ExportDocument): List<UnlockDropRow> {
        val lastLevel = minOf(levelOf(document), Drops.LAST_DROP_LEVEL)
        val events = (XpCalculator.FIRST_LEVEL + 1..lastLevel).map { DropEvent.LevelReached(it).key } +
            document.achievement.map { DropEvent.AchievementUnlocked(it.achievementId).key }
        return events.distinct().map {
            UnlockDropRow(
                event = it,
                itemKey = null,
                rolledAt = document.exportedAt,
                seen = true,
            )
        }
    }

    private fun fromThree(document: ExportDocument): ExportDocument {
        val juvenile = XpCalculator.xpRequiredForLevel(PetStage.JUVENILE.fromLevel)
        return document.copy(
            schemaVersion = ExportDocument.SCHEMA_VERSION,
            pet = document.pet.map {
                it.copy(
                    branch = null,
                    steadfast = false,
                    formSeen = "${it.speciesId}.juvenile".takeIf { _ -> it.xp >= juvenile },
                )
            },
        )
    }

    /** What version 2 would have unlocked for a version 1 [document]'s training, as of its export. */
    private fun milestonesEarned(document: ExportDocument): List<PetUnlockRow> {
        val finished = document.workoutSession.filter { !it.isInProgress }.mapTo(mutableSetOf()) { it.id }
        val exercises = document.sessionExercise.filter { it.sessionId in finished }.mapTo(mutableSetOf()) { it.id }
        val distance = document.workoutSet
            .filter { it.isCompleted && it.sessionExerciseId in exercises }
            .sumOf { (it.distance ?: 0L).toDouble() }
        return VersionTwoMilestones.earned(
            level = levelOf(document),
            bestStreakWeeks = document.userProgress.maxOfOrNull { maxOf(it.currentStreak, it.longestStreak) } ?: 0,
            distanceCentimetres = distance.toLong(),
        ).map { PetUnlockRow(key = it, unlockedAt = document.exportedAt) }
    }

    /** The level [document] restores at: the stored one, or, outside the curve, the one its total buys. */
    private fun levelOf(document: ExportDocument): Int =
        document.userProgress.maxOfOrNull { row ->
            row.currentLevel.takeIf { it in XpCalculator.FIRST_LEVEL..XpCalculator.MAX_LEVEL }
                ?: XpCalculator.levelForTotalXp(row.totalXp.coerceIn(0, XpCalculator.MAX_TOTAL_XP))
        } ?: XpCalculator.FIRST_LEVEL

    private fun Long.saturatingIncrement(): Long = if (this == Long.MAX_VALUE) this else this + 1
}
