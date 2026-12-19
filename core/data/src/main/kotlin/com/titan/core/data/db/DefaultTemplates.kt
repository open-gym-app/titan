package com.titan.core.data.db

import androidx.annotation.StringRes
import com.titan.core.data.R
import com.titan.core.data.db.projection.SeededExerciseKeyRow
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.EquipmentType.BARBELL
import com.titan.core.domain.model.EquipmentType.BODYWEIGHT
import com.titan.core.domain.model.EquipmentType.CABLE
import com.titan.core.domain.model.EquipmentType.DUMBBELL
import com.titan.core.domain.model.EquipmentType.EZ_CURL_BAR
import com.titan.core.domain.model.EquipmentType.KETTLEBELL
import com.titan.core.domain.model.EquipmentType.MACHINE
import com.titan.core.domain.model.EquipmentType.OTHER
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExerciseDraft

/**
 * The templates a new install starts with. Names are string resources; exercises are referenced by name and equipment.
 * Only reps are planned.
 */
internal object DefaultTemplates {

    private const val HIIT_ROUNDS = 4
    private const val ROW_INTERVALS = 5

    // Declared above [all], which reads it on initialisation.
    private val WARMUP = PlannedSet(setType = SetType.WARMUP)
    private val INTERVAL = PlannedSet(setType = SetType.INTERVAL)

    val all: List<DefaultTemplateSpec> = listOf(
        template(R.string.default_template_push, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Bench Press - Medium Grip", BARBELL, sets = 4, reps = 8)
            lift("Barbell Shoulder Press", BARBELL, sets = 3, reps = 10)
            lift("Incline Dumbbell Press", DUMBBELL, sets = 3, reps = 10)
            lift("Side Lateral Raise", DUMBBELL, sets = 3, reps = 15)
            lift("Triceps Pushdown - Rope Attachment", CABLE, sets = 3, reps = 12)
            lift("Dips - Triceps Version", BODYWEIGHT, sets = 3, reps = 10)
        },
        template(R.string.default_template_pull, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Deadlift", BARBELL, sets = 3, reps = 5)
            lift("Pullups", BODYWEIGHT, sets = 3, reps = 8)
            lift("Bent Over Barbell Row", BARBELL, sets = 3, reps = 10)
            lift("Seated Cable Rows", CABLE, sets = 3, reps = 12)
            lift("Face Pull", CABLE, sets = 3, reps = 15)
            lift("Barbell Curl", BARBELL, sets = 3, reps = 12)
        },
        template(R.string.default_template_legs, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Squat", BARBELL, sets = 4, reps = 8)
            lift("Romanian Deadlift", BARBELL, sets = 3, reps = 10)
            lift("Leg Press", MACHINE, sets = 3, reps = 12)
            lift("Dumbbell Lunges", DUMBBELL, sets = 3, reps = 12)
            lift("Lying Leg Curls", MACHINE, sets = 3, reps = 12)
            lift("Standing Calf Raises", MACHINE, sets = 4, reps = 15)
        },
        template(R.string.default_template_chest, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Bench Press - Medium Grip", BARBELL, sets = 4, reps = 8)
            lift("Incline Dumbbell Press", DUMBBELL, sets = 3, reps = 10)
            lift("Dumbbell Flyes", DUMBBELL, sets = 3, reps = 12)
            lift("Cable Crossover", CABLE, sets = 3, reps = 15)
            lift("Pushups", BODYWEIGHT, sets = 3, reps = 15)
        },
        template(R.string.default_template_back, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Deadlift", BARBELL, sets = 3, reps = 5)
            lift("Wide-Grip Lat Pulldown", CABLE, sets = 3, reps = 10)
            lift("Bent Over Barbell Row", BARBELL, sets = 3, reps = 10)
            lift("One-Arm Dumbbell Row", DUMBBELL, sets = 3, reps = 12)
            lift("Straight-Arm Pulldown", CABLE, sets = 3, reps = 15)
            lift("Hyperextensions (Back Extensions)", OTHER, sets = 3, reps = 15)
        },
        template(R.string.default_template_shoulders, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Shoulder Press", BARBELL, sets = 4, reps = 8)
            lift("Side Lateral Raise", DUMBBELL, sets = 4, reps = 15)
            lift("Front Dumbbell Raise", DUMBBELL, sets = 3, reps = 12)
            lift("Reverse Flyes", DUMBBELL, sets = 3, reps = 15)
            lift("Face Pull", CABLE, sets = 3, reps = 15)
            lift("Dumbbell Shrug", DUMBBELL, sets = 3, reps = 12)
        },
        template(R.string.default_template_arms, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Curl", BARBELL, sets = 3, reps = 10, superset = 0)
            lift("EZ-Bar Skullcrusher", EZ_CURL_BAR, sets = 3, reps = 10, superset = 0)
            lift("Hammer Curls", DUMBBELL, sets = 3, reps = 12, superset = 1)
            lift("Triceps Pushdown - Rope Attachment", CABLE, sets = 3, reps = 12, superset = 1)
            lift("Incline Dumbbell Curl", DUMBBELL, sets = 3, reps = 12, superset = 2)
            lift("Standing Dumbbell Triceps Extension", DUMBBELL, sets = 3, reps = 12, superset = 2)
        },
        template(R.string.default_template_abs, TemplateCategory.GENERAL) {
            hold("Plank", BODYWEIGHT, sets = 3)
            lift("Crunches", BODYWEIGHT, sets = 3, reps = 20)
            lift("Hanging Leg Raise", BODYWEIGHT, sets = 3, reps = 12)
            lift("Russian Twist", BODYWEIGHT, sets = 3, reps = 20)
            lift("Dead Bug", BODYWEIGHT, sets = 3, reps = 10)
            hold("Side Bridge", BODYWEIGHT, sets = 3)
        },
        template(R.string.default_template_upper_body, TemplateCategory.STRENGTH) {
            lift("Barbell Bench Press - Medium Grip", BARBELL, sets = 4, reps = 6)
            lift("Bent Over Barbell Row", BARBELL, sets = 4, reps = 6)
            lift("Standing Military Press", BARBELL, sets = 3, reps = 8)
            lift("Pullups", BODYWEIGHT, sets = 3, reps = 8)
            lift("Dumbbell Bicep Curl", DUMBBELL, sets = 3, reps = 12)
            lift("Triceps Pushdown", CABLE, sets = 3, reps = 12)
        },
        template(R.string.default_template_lower_body, TemplateCategory.STRENGTH) {
            lift("Barbell Squat", BARBELL, sets = 4, reps = 6)
            lift("Romanian Deadlift", BARBELL, sets = 3, reps = 8)
            lift("Leg Press", MACHINE, sets = 3, reps = 10)
            lift("Lying Leg Curls", MACHINE, sets = 3, reps = 12)
            lift("Barbell Hip Thrust", BARBELL, sets = 3, reps = 10)
            lift("Seated Calf Raise", MACHINE, sets = 3, reps = 15)
        },
        template(R.string.default_template_full_body, TemplateCategory.STRENGTH) {
            lift("Barbell Squat", BARBELL, sets = 3, reps = 5)
            lift("Barbell Bench Press - Medium Grip", BARBELL, sets = 3, reps = 5)
            lift("Bent Over Barbell Row", BARBELL, sets = 3, reps = 5)
            lift("Standing Military Press", BARBELL, sets = 3, reps = 8)
            lift("Barbell Deadlift", BARBELL, sets = 1, reps = 5)
            hold("Plank", BODYWEIGHT, sets = 3)
        },
        template(R.string.default_template_glutes, TemplateCategory.HYPERTROPHY) {
            lift("Barbell Hip Thrust", BARBELL, sets = 4, reps = 10)
            lift("Romanian Deadlift", BARBELL, sets = 3, reps = 10)
            lift("Bodyweight Walking Lunge", OTHER, sets = 3, reps = 12)
            lift("Single Leg Glute Bridge", BODYWEIGHT, sets = 3, reps = 12)
            lift("Glute Kickback", BODYWEIGHT, sets = 3, reps = 15)
            lift("Goblet Squat", KETTLEBELL, sets = 3, reps = 12)
        },
        template(R.string.default_template_bodyweight, TemplateCategory.GENERAL) {
            lift("Bodyweight Squat", BODYWEIGHT, sets = 3, reps = 15)
            lift("Pushups", BODYWEIGHT, sets = 3, reps = 12)
            lift("Inverted Row", OTHER, sets = 3, reps = 10)
            lift("Bodyweight Walking Lunge", OTHER, sets = 3, reps = 12)
            lift("Bench Dips", BODYWEIGHT, sets = 3, reps = 12)
            lift("Mountain Climbers", OTHER, sets = 3, reps = 20)
            hold("Plank", BODYWEIGHT, sets = 3)
        },
        template(R.string.default_template_hiit, TemplateCategory.ENDURANCE) {
            sets("Rope Jumping", OTHER, List(HIIT_ROUNDS) { INTERVAL }, superset = 0)
            sets("Freehand Jump Squat", BODYWEIGHT, List(HIIT_ROUNDS) { INTERVAL }, superset = 0)
            sets("Mountain Climbers", OTHER, List(HIIT_ROUNDS) { INTERVAL }, superset = 0)
            sets("Plyo Push-up", BODYWEIGHT, List(HIIT_ROUNDS) { INTERVAL }, superset = 0)
            sets("Front Box Jump", OTHER, List(HIIT_ROUNDS) { INTERVAL }, superset = 0)
        },
        template(R.string.default_template_bike, TemplateCategory.ENDURANCE) {
            sets("Bicycling", OTHER, listOf(WARMUP, PlannedSet()))
        },
        template(R.string.default_template_row, TemplateCategory.ENDURANCE) {
            sets("Rowing, Stationary", MACHINE, listOf(WARMUP) + List(ROW_INTERVALS) { INTERVAL } + PlannedSet())
        },
        template(R.string.default_template_stretch, TemplateCategory.MOBILITY) {
            hold("Cat Stretch", OTHER, sets = 2)
            hold("Child's Pose", OTHER, sets = 2)
            hold("Kneeling Hip Flexor", OTHER, sets = 2)
            hold("Standing Hamstring and Calf Stretch", OTHER, sets = 2)
            hold("All Fours Quad Stretch", BODYWEIGHT, sets = 2)
            hold("Chest And Front Of Shoulder Stretch", OTHER, sets = 2)
            hold("Shoulder Stretch", OTHER, sets = 2)
            hold("Spinal Stretch", OTHER, sets = 2)
        },
    )

    val exerciseNames: Set<String> = all.flatMapTo(mutableSetOf()) { spec -> spec.exercises.map { it.key.name } }

    /** A lookup from a default's reference to the seeded row it names, over [rows]. */
    fun resolverOver(rows: List<SeededExerciseKeyRow>): (SeedExerciseKey) -> Long? {
        val ids = rows.associate { (it.name to it.equipmentType) to it.id }
        return { key -> ids[key.name to key.equipmentType.name] }
    }

    private fun template(
        @StringRes nameRes: Int,
        category: TemplateCategory,
        exercises: DefaultTemplateBuilder.() -> Unit,
    ) = DefaultTemplateSpec(
        nameRes = nameRes,
        category = category,
        exercises = DefaultTemplateBuilder().apply(exercises).exercises.toList(),
    )
}

/** One default template: its name as a string resource and its exercises by catalogue key. */
internal data class DefaultTemplateSpec(
    @param:StringRes val nameRes: Int,
    val category: TemplateCategory,
    val exercises: List<DefaultExerciseSpec>,
) {

    /** The exercises as drafts, or null if [resolve] finds no row for one of them. */
    fun toDrafts(resolve: (SeedExerciseKey) -> Long?): List<TemplateExerciseDraft>? =
        exercises.map { exercise ->
            TemplateExerciseDraft(
                exerciseId = resolve(exercise.key) ?: return null,
                sets = exercise.sets,
                supersetGroup = exercise.supersetGroup,
            )
        }
}

/**
 * One exercise of a [DefaultTemplateSpec].
 *
 * @property supersetGroup in the canonical form `Supersets.normalize` produces — numbered from 0, contiguous, at least
 *   two members.
 */
internal data class DefaultExerciseSpec(
    val key: SeedExerciseKey,
    val sets: List<PlannedSet>,
    val supersetGroup: Int?,
)

/** A seeded exercise's catalogue key: name and equipment, on a row with no machine brand. */
internal data class SeedExerciseKey(
    val name: String,
    val equipmentType: EquipmentType,
)

internal class DefaultTemplateBuilder {

    val exercises = mutableListOf<DefaultExerciseSpec>()

    /** [sets] working sets of [reps] reps. */
    fun lift(
        name: String,
        equipment: EquipmentType,
        sets: Int,
        reps: Int,
        superset: Int? = null,
    ) = sets(name, equipment, List(sets) { PlannedSet(reps = reps) }, superset)

    /** [sets] sets with no figure planned: a hold or a stretch, timed on the day. */
    fun hold(
        name: String,
        equipment: EquipmentType,
        sets: Int,
    ) = sets(name, equipment, List(sets) { PlannedSet() }, superset = null)

    fun sets(
        name: String,
        equipment: EquipmentType,
        sets: List<PlannedSet>,
        superset: Int? = null,
    ) {
        exercises += DefaultExerciseSpec(
            key = SeedExerciseKey(name, equipment),
            sets = sets,
            supersetGroup = superset,
        )
    }
}
