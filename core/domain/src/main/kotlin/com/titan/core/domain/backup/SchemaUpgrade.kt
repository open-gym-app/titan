package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.GearSlot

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
 * The one table it fills rather than empties is `session_pet_claim`: a claim for every finished
 * session in the file, the backfill `MIGRATION_1_2` writes on an upgraded install. Those sessions
 * were finished before any pet existed, so their pet growth is spent the way a session finished
 * with no active pet spends it; restored without a claim, a later re-entry of their cascade would
 * bill the first pet hatched for all of them. A session imported from Health Connect is left
 * unclaimed, as a version 2 install leaves it: no cascade ever runs for one, so it has no growth
 * to spend. A version 1 writer never wrote one, so only a file put together by hand holds it.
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
 * Version 3 is the titan's life as a simulation (`TitanSimulation`), with habitats worn as gear.
 * Two things a version 2 file holds change meaning, and `MIGRATION_2_3` changes them the same way
 * on an upgraded install:
 *
 * - `pet_state` keeps only `fuel` and `updated_at`, now the checkpoint the simulation starts from.
 *   The energy, spirit and chosen activity a version 2 row also holds are dropped on decode. Its
 *   `updated_at` moves on by one millisecond: a version 2 feed wrote the row and the meal in the
 *   same instant, so the row's fuel already counts that meal, and a checkpoint counts only the
 *   meals *before* its moment.
 * - The `home` loadout slot is the [GearSlot.HABITAT] slot: a place made home is the habitat worn.
 *   The place keys are the habitat gear keys, so `pet_unlock` needs nothing.
 */
internal object SchemaUpgrade {

    /** The versions below the current one that [toCurrent] carries forward. */
    val READABLE_OLDER_VERSIONS: Set<Int> = setOf(1, 2)

    /** The loadout slot a version 2 file stores a titan's home in. */
    private const val VERSION_TWO_HOME_SLOT = "home"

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
            2 -> fromTwo(document)
            1 -> fromTwo(fromOne(document))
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
            petUnlock = emptyList(),
            deletedHealthConnectSession = emptyList(),
        )

    private fun fromTwo(document: ExportDocument): ExportDocument =
        document.copy(
            schemaVersion = ExportDocument.SCHEMA_VERSION,
            petState = document.petState.map { it.copy(updatedAt = it.updatedAt.saturatingIncrement()) },
            petLoadout = document.petLoadout.map {
                if (it.slot == VERSION_TWO_HOME_SLOT) it.copy(slot = GearSlot.HABITAT.key) else it
            },
        )

    private fun Long.saturatingIncrement(): Long = if (this == Long.MAX_VALUE) this else this + 1
}
