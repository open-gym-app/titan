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

/**
 * The up-converters that let a file written at an older `schema_version` restore on this build.
 *
 * A reader refuses every version it has no converter for, newer ones always. Each version listed
 * here owes a row in docs/export-schema.md's version-history table.
 *
 * ### 1 → 2
 *
 * Version 2 added tables and changed almost nothing that version 1 already held, so the
 * conversion is mostly the version stamp and **empty arrays for the new tables** — whatever rows a version 1 file
 * claims to hold under those keys. A version 1 writer never wrote them, so anything found there
 * was put there by hand, and it is dropped rather than restored unvalidated under an older
 * version's name. The rows are dropped only once the document has decoded: one of those keys
 * holding something that is not this version's rows is malformed JSON, as for any other key.
 *
 * It fills `session_pet_claim` rather than emptying it: a claim for every finished
 * session in the file, the backfill `MIGRATION_1_2` writes on an upgraded install. Those sessions
 * were finished before any pet existed, so their pet growth is spent the way a session finished
 * with no active pet spends it; restored without a claim, a later re-entry of their cascade would
 * bill the first pet hatched for all of them. A session imported from Health Connect is left
 * unclaimed, as a version 2 install leaves it: no cascade ever runs for one, so it has no growth
 * to spend. A version 1 writer never wrote one, so only a file put together by hand holds it.
 *
 * `pet_unlock` is filled too, as `MIGRATION_1_2` fills it: with what version 2's milestones
 * ([VersionTwoMilestones]) give the file's level, best streak and distance, stamped with its
 * `exported_at`. The 2 → 3 step claims those milestones as paid, so nothing would give them later.
 *
 * It fills two columns. The calories' source of a finished session without a figure is marked
 * `USER` as `MIGRATION_1_2` marks it: version 1 cleared a figure without a trace, so an empty one
 * may be the user's word that the workout was not measured, and only that marker keeps a figure
 * read from Health Connect out of it. A session imported from Health Connect is left as it is, as
 * for the claims: version 1 never cleared one, nor wrote one. And `exercise.workout_activity` is
 * filled on the seeded cardio rows Health Connect has a type for, as `MIGRATION_1_2` fills it on an
 * upgraded install: the file's catalogue replaces the seed's on a restore, so without it a history
 * restored from version 1 would write every treadmill run to Health Connect as "other workout".
 * See [VersionOneSeedActivities] for why a match by name is safe on these rows; every other
 * exercise gets no activity, whatever the file claims. Every other row comes back as the file
 * holds it.
 *
 * ### 2 → 3
 *
 * Version 3 is the titan's life as a simulation (`TitanSimulation`), with gear and habitats
 * dropped by level-ups and achievements, gear worn on body slots and the habitat a backdrop.
 * What a version 2 file holds changes the way `MIGRATION_2_3` changes it on an upgraded install:
 *
 * - `pet_state` keeps only `fuel` and `updated_at`, now the checkpoint the simulation starts from.
 *   The energy, spirit and chosen activity a version 2 row also holds are dropped on decode. Its
 *   `updated_at` moves on by one millisecond: a version 2 feed wrote the row and the meal in the
 *   same instant, so the row's fuel already counts that meal, and a checkpoint counts only the
 *   meals *before* its moment.
 * - A `home` loadout row becomes the pet's `pet_backdrop`: the place made home is the habitat shown
 *   behind it. The place keys are the habitat keys, so `pet_unlock` keeps every key.
 * - Every `pet_unlock` row was earned before drops, so it has no `origin`, and it was already on
 *   show, so it is seen (`seen_at`) as of its unlock, as `MIGRATION_2_3` backfills them.
 * - The other loadout slots move onto the body ([GearSlot]): `face` becomes `eyes`, and `chest`
 *   becomes `neck` unless the pet already wears something there, which keeps its place. `head`,
 *   `neck`, `back` and `hands` stay as they are.
 * - Every level from the second up to `user_progress`'s and every achievement held gets a claim in
 *   `unlock_drop` that dropped nothing and has been seen, stamped with the file's `exported_at`.
 *   Version 2 paid those milestones with its own unlocks, which the file already holds; without a
 *   claim, the restore's drop step would roll them all over again.
 *
 * A version 2 writer never wrote `pet_backdrop` or `unlock_drop`, so whatever a file holds under
 * those keys is dropped, as for version 1's new tables.
 *
 * ### 3 → 4
 *
 * Version 4 is the titan's evolution: `pet.branch`, `pet.steadfast` and `pet.form_seen`. A version
 * 3 file holds none of them, so its pets restore with no branch and no trim, and
 * `SettlePetEvolutionUseCase` decides both from the restored history, as it does after
 * `MIGRATION_3_4` on an upgraded install. The converter writes what that migration writes: every
 * pet at the juvenile stage or past it was last shown as its juvenile form, so the form it is
 * settled into is announced once rather than appearing in silence.
 */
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
     * A document already at the current version is returned as it is.
     *
     * @throws IllegalArgumentException for a version this build cannot read. The decoder asks
     *   only about versions it has already checked against [READABLE_OLDER_VERSIONS].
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

    /**
     * Version 2's [loadout] on version 3's body slots. A renamed slot gives way to a row already
     * on its new slot, which keeps its place; a slot not renamed is kept as it is, known or not.
     */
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
        // Summed in floating point, as the migration's `TOTAL` is, so it saturates rather than overflows.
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
