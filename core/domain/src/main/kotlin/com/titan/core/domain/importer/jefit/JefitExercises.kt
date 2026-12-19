package com.titan.core.domain.importer.jefit

import com.titan.core.domain.importer.ExerciseMatcher
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.model.ExerciseType

/** Which exercise a JEFIT row means. */
internal data class JefitExerciseKey(private val id: String) {
    companion object {

        /** The exercise a row naming [exerciseId] in [system], called [name], means; null when it names none. */
        fun of(
            exerciseId: String?,
            system: String?,
            name: String?,
        ): JefitExerciseKey? =
            when {
                exerciseId != null -> JefitExerciseKey("${system.orEmpty()}#$exerciseId")
                name != null -> JefitExerciseKey("name#${ExerciseMatcher.normalised(name)}")
                else -> null
            }

        /** The key of the user's own exercise whose CUSTOM EXERCISES row has [id]. */
        fun custom(id: String?): JefitExerciseKey? = id?.let { of(it, CUSTOM_LIBRARY, null) }

        /** `belongSys` for an exercise the user created. */
        const val CUSTOM_LIBRARY = "0"
    }
}

/** One row of EXERCISE LOGS: one exercise of one workout, and every set of it, packed into [packed]. */
internal class JefitLog(row: JefitRow) {
    val id: String? = row[JefitColumn.ID]
    val key: JefitExerciseKey? = JefitExerciseKey.of(
        row[JefitColumn.EXERCISE_ID],
        row[JefitColumn.SYSTEM],
        row[JefitColumn.EXERCISE_NAME],
    )
    val name: String? = row[JefitColumn.EXERCISE_NAME]
    val date: String? = row[JefitColumn.DATE]
    val session: String? = row[JefitColumn.SESSION]
    val packed: String? = row[JefitColumn.LOGS]
    val intervals: String? = row[JefitColumn.INTERVALS]
}

/** Every exercise a JEFIT export names, each built once from everything the export says about it. */
internal class JefitExercises(
    tables: JefitTables,
    logs: List<JefitLog>,
    routineLines: List<JefitRow>,
    notes: List<JefitRow>,
    cardioLogIds: Set<String>,
) {
    private val names = SuffixedExerciseNames(JEFIT_CATALOGUE_NAMES, leadingEquipment = true)
    private val custom = tables.rows(JefitSection.CUSTOM_EXERCISES, JefitColumn.ID, JefitColumn.NAME)
        .mapNotNull { row -> JefitExerciseKey.custom(row[JefitColumn.ID])?.let { it to row } }
        .toMap()
    private val routineByKey = routineLines.groupBy(::routineKey)

    /** Each exercise's name in its most recent log, a later log in the file winning a tie. */
    private val logNames: Map<JefitExerciseKey, String> = buildMap {
        logs.sortedBy { it.date.orEmpty() }.forEach { log ->
            val key = log.key
            val name = log.name
            if (key != null && name != null) put(key, name)
        }
    }
    private val noteNames = notes.mapNotNull { row ->
        val key = JefitExerciseKey.of(row[JefitColumn.EXERCISE_ID], row[JefitColumn.SYSTEM], null)
        row[JefitColumn.NOTE_TITLE]?.let { title -> key?.let { it to title } }
    }.toMap()
    private val cardioByLog = logs.filter { it.id in cardioLogIds }.mapNotNullTo(HashSet(), JefitLog::key)

    private val built = HashMap<JefitExerciseKey, ImportedExercise>()
    private val cardio = HashMap<JefitExerciseKey, Boolean>()
    private val assisted = HashMap<JefitExerciseKey, Boolean>()

    /** The exercise [key] means. */
    operator fun get(key: JefitExerciseKey): ImportedExercise = built.getOrPut(key) { build(key) }

    /** The exercises the user created, whether or not anything else names them. */
    val library: List<ImportedExercise>
        get() = custom.keys.map(::get)

    /**
     * Whether the export says [key] is logged as cardio: JEFIT files it under Cardio, or lists one of its logs among
     * its cardio logs.
     */
    fun isCardio(key: JefitExerciseKey): Boolean =
        cardio.getOrPut(key) { bodyPart(key) == CARDIO_BODY_PART || key in cardioByLog }

    /** Whether [key] is an assisted variation, whose weight is the counterweight a machine took off. */
    fun isAssisted(key: JefitExerciseKey): Boolean =
        assisted.getOrPut(key) { SuffixedExerciseNames.namesAssistance(get(key).name) }

    /** The routine line [row]'s exercise. */
    fun routineKey(row: JefitRow): JefitExerciseKey? =
        JefitExerciseKey.of(
            row[JefitColumn.ROUTINE_EXERCISE_ID],
            row[JefitColumn.SYSTEM],
            row[JefitColumn.ROUTINE_EXERCISE_NAME],
        )

    private fun build(key: JefitExerciseKey): ImportedExercise {
        val lines = routineByKey[key].orEmpty()
        val name = custom[key]?.get(JefitColumn.NAME)
            ?: logNames[key]
            ?: lines.firstNotNullOfOrNull { it[JefitColumn.ROUTINE_EXERCISE_NAME] }
            ?: noteNames[key]
            ?: UNNAMED_CARDIO[key]
        val bodyPart = bodyPart(key)
        return names.exercise(name.orEmpty()).copy(
            type = ExerciseType.ENDURANCE.takeIf { bodyPart == CARDIO_BODY_PART },
            primaryMuscle = bodyPart?.let(BODY_PART_MUSCLES::get),
            notes = SourceValues.note(custom[key]?.get(JefitColumn.DESCRIPTION)),
            defaultRestSeconds = lines.firstNotNullOfOrNull { line -> line.whole(JefitColumn.REST)?.takeIf { it > 0 } },
        )
    }

    private fun bodyPart(key: JefitExerciseKey): Int? =
        (custom[key]?.let(::listOf).orEmpty() + routineByKey[key].orEmpty())
            .firstNotNullOfOrNull { it.whole(JefitColumn.BODY_PART) }
            ?.toInt()

    private companion object {

        /**
         * JEFIT's own cardio exercises that its health and watch imports log with no name, by id, to the name the same
         * id carries where JEFIT names it: in two real exports, 316 is "Rowing", 317 "Running" and 321 "Treadmill
         * Running".
         */
        val UNNAMED_CARDIO: Map<JefitExerciseKey, String> = mapOf(
            "316" to "Rowing",
            "317" to "Running",
            "321" to "Treadmill Running",
        ).mapKeys { (id, _) -> checkNotNull(JefitExerciseKey.of(id, JEFIT_LIBRARY, null)) }

        /** `belongSys` for an exercise of JEFIT's own library. */
        const val JEFIT_LIBRARY = "1"

        /** JEFIT's body part for cardio exercises. */
        const val CARDIO_BODY_PART = 10

        /** JEFIT's body parts that are one of Titan's muscle groups, to the group's `muscle_group.name`. */
        val BODY_PART_MUSCLES: Map<Int, String> = mapOf(
            0 to "ABDOMINALS",
            2 to "BICEPS",
            3 to "CHEST",
            4 to "FOREARMS",
            5 to "GLUTES",
            6 to "SHOULDERS",
            7 to "TRICEPS",
            9 to "CALVES",
        )
    }
}
