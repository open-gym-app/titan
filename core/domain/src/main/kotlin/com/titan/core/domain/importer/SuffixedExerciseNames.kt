package com.titan.core.domain.importer

import com.titan.core.domain.model.EquipmentType

/**
 * Turns exercise names that carry their equipment in a trailing parenthesis — Strong's "Bench Press (Barbell)", a
 * convention Hevy's library shares — into [ImportedExercise]s.
 *
 * @param catalogueNames a source name, as the source writes it, to the name of the catalogue exercise it is known to
 *   be.
 * @param leadingEquipment whether the first words of a name may say its equipment; see above.
 */
class SuffixedExerciseNames(
    catalogueNames: Map<String, String>,
    private val leadingEquipment: Boolean = false,
) {

    private val aliases: Map<String, String> = catalogueNames.mapKeys { (name, _) -> ExerciseMatcher.normalised(name) }

    /** The exercise the source calls [name]. */
    fun exercise(name: String): ImportedExercise {
        val trimmed = name.trim()
        val (base, label) = split(trimmed)
        val equipment = label?.let(::equipmentOf)
        return ImportedExercise(
            name = trimmed,
            catalogueName = aliases[ExerciseMatcher.normalised(trimmed)] ?: base.takeIf { equipment != null },
            equipment = equipment ?: if (leadingEquipment) leadingEquipmentOf(trimmed) else null,
        )
    }

    companion object {

        private val SUFFIXED = Regex("(.*\\S)\\s*\\(([^()]*)\\)")

        /** Equipment names as these sources write them, by [ExerciseMatcher.normalised] label. */
        private val EQUIPMENT = mapOf(
            "barbell" to EquipmentType.BARBELL,
            "dumbbell" to EquipmentType.DUMBBELL,
            "dumbbells" to EquipmentType.DUMBBELL,
            "machine" to EquipmentType.MACHINE,
            "smith machine" to EquipmentType.MACHINE,
            "smith" to EquipmentType.MACHINE,
            "plate loaded" to EquipmentType.MACHINE,
            "treadmill" to EquipmentType.MACHINE,
            "cable" to EquipmentType.CABLE,
            "kettlebell" to EquipmentType.KETTLEBELL,
            "band" to EquipmentType.BAND,
            "resistance band" to EquipmentType.BAND,
            "bodyweight" to EquipmentType.BODYWEIGHT,
            "ez bar" to EquipmentType.EZ_CURL_BAR,
            "ez curl bar" to EquipmentType.EZ_CURL_BAR,
            "medicine ball" to EquipmentType.MEDICINE_BALL,
            "stability ball" to EquipmentType.EXERCISE_BALL,
            "swiss ball" to EquipmentType.EXERCISE_BALL,
            "exercise ball" to EquipmentType.EXERCISE_BALL,
            "foam roller" to EquipmentType.FOAM_ROLL,
            "foam roll" to EquipmentType.FOAM_ROLL,
        )

        /**
         * [name] as what comes before a trailing parenthesis and what is inside it — `("Bench Press", "Barbell")` — or
         * `(name, null)` when it does not end in one.
         */
        fun split(name: String): Pair<String, String?> {
            val match = SUFFIXED.matchEntire(name.trim()) ?: return name.trim() to null
            return match.groupValues[1] to match.groupValues[2].trim()
        }

        /**
         * The equipment [label] names, or null when it names none Titan has a value for, or is not equipment at all
         * ("Assisted", "Single Arm").
         */
        fun equipmentOf(label: String): EquipmentType? =
            EQUIPMENT[ExerciseMatcher.normalised(label.substringBefore(" - "))]

        /**
         * The equipment the first words of [name] name — "Barbell" in "Barbell Bench Press", "Smith Machine" in "Smith
         * Machine Squat" — or null when they name none, or are the whole name.
         */
        fun leadingEquipmentOf(name: String): EquipmentType? {
            val normalised = ExerciseMatcher.normalised(name)
            return LEADING.firstOrNull { label -> normalised.startsWith("$label ") }?.let(EQUIPMENT::get)
        }

        /** The labels in [EQUIPMENT] [leadingEquipmentOf] reads, longest first. */
        private val LEADING = (EQUIPMENT.keys - setOf("band", "resistance band", "bodyweight", "smith"))
            .sortedByDescending(String::length)

        /**
         * Whether [name] is the assisted variation of a movement — "Pull Up (Assisted)" — whose weight is the
         * counterweight a machine took off.
         */
        fun isAssisted(name: String): Boolean = split(name).second.equals(ASSISTED, ignoreCase = true)

        /**
         * Whether [name] calls itself assisted anywhere: in a parenthesis, as [isAssisted] reads it, or as a word of
         * the name, as libraries that put the variation in front of the movement write it ("Assisted Chin Up" in
         * Fitbod, "Machine Assisted Pull-Up" in JEFIT).
         */
        fun namesAssistance(name: String): Boolean =
            isAssisted(name) || ASSISTED_WORD in ExerciseMatcher.normalised(name).split(' ')

        private const val ASSISTED = "Assisted"
        private const val ASSISTED_WORD = "assisted"
    }
}
