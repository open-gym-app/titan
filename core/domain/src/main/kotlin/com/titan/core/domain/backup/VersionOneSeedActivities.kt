package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.WorkoutActivity

/**
 * The [WorkoutActivity] of every seeded exercise that has one, for the two places that meet a
 * seeded row written before `exercise.workout_activity` existed: `MIGRATION_1_2`, over a version 1
 * install's catalogue, and [SchemaUpgrade], over a version 1 file's.
 *
 * It is not how an exercise gets its activity. On a fresh install the seed generator writes the
 * column (`tools/seed/generate_seed.py`), and from then on the row carries it through any edit. A
 * table keyed by name is what the column exists to avoid, since a rename would leave the row
 * behind; it is safe here only because of the rows it is applied to. Version 1 never let a seeded
 * exercise be renamed — the exercise editor opens on a custom one only — and a custom row is never
 * matched, so every row this finds is still called what the seed called it.
 *
 * Matched on the catalogue's natural key, name and equipment on a row with no machine brand, the
 * key the default templates resolve seeded rows by. Never on the id: the seed's ids are positional
 * and move whenever the catalogue is regenerated. `DatabaseSeedTest` holds this list to the seed,
 * entry for entry, so the two cannot drift apart.
 */
object VersionOneSeedActivities {

    /** One seeded exercise, by natural key, and its activity. */
    data class Entry(
        val name: String,
        val equipmentType: EquipmentType,
        val activity: WorkoutActivity,
    )

    val ENTRIES: List<Entry> = listOf(
        Entry("Bicycling", EquipmentType.OTHER, WorkoutActivity.BIKING),
        Entry("Bicycling, Stationary", EquipmentType.MACHINE, WorkoutActivity.BIKING),
        Entry("Elliptical Trainer", EquipmentType.MACHINE, WorkoutActivity.ELLIPTICAL),
        Entry("Jogging, Treadmill", EquipmentType.MACHINE, WorkoutActivity.RUNNING),
        Entry("Recumbent Bike", EquipmentType.MACHINE, WorkoutActivity.BIKING),
        Entry("Rowing, Stationary", EquipmentType.MACHINE, WorkoutActivity.ROWING),
        Entry("Running, Treadmill", EquipmentType.MACHINE, WorkoutActivity.RUNNING),
        Entry("Skating", EquipmentType.OTHER, WorkoutActivity.SKATING),
        Entry("Stairmaster", EquipmentType.MACHINE, WorkoutActivity.STAIR_CLIMBING),
        Entry("Step Mill", EquipmentType.MACHINE, WorkoutActivity.STAIR_CLIMBING),
        Entry("Trail Running/Walking", EquipmentType.OTHER, WorkoutActivity.RUNNING),
        Entry("Walking, Treadmill", EquipmentType.MACHINE, WorkoutActivity.WALKING),
    )

    private val byKey: Map<Pair<String, String>, WorkoutActivity> =
        ENTRIES.associate { (it.name to it.equipmentType.name) to it.activity }

    /** The activity a version 1 [row] is owed: its seeded exercise's, or null for any other row. */
    fun of(row: ExerciseRow): WorkoutActivity? =
        if (row.isCustom || row.machineBrand != null || row.equipmentType == null) {
            null
        } else {
            byKey[row.name to row.equipmentType]
        }
}
