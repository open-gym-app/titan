package com.titan.core.domain.importer

import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import java.text.Normalizer
import java.util.Locale

/** Finds the exercise already on the device that an [ImportedExercise] names, if there is one. */
class ExerciseMatcher(existing: List<Exercise>) {

    private val byName: Map<String, List<Exercise>> = existing
        .sortedBy(Exercise::id)
        .groupBy { normalised(it.name) }

    /** The existing exercise [imported] is, logged as [type], or null when there is none. */
    fun match(
        imported: ImportedExercise,
        type: ExerciseType,
    ): Exercise? =
        listOfNotNull(imported.catalogueName, imported.name)
            .asSequence()
            .mapNotNull { name -> byName[normalised(name)] }
            .mapNotNull { candidates -> candidates.firstOrNull { it.fits(type, imported.equipment) } }
            .firstOrNull()

    private fun Exercise.fits(
        type: ExerciseType,
        equipment: EquipmentType?,
    ): Boolean = this.type == type && (equipment == null || equipmentType == null || equipmentType == equipment)

    companion object {

        private val COMBINING_MARKS = Regex("\\p{M}+")
        private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

        /**
         * [name] reduced to what two spellings of one exercise name have in common: no accents, no case, no
         * punctuation, single spaces.
         */
        fun normalised(name: String): String =
            Normalizer.normalize(name, Normalizer.Form.NFKD)
                .replace(COMBINING_MARKS, "")
                .lowercase(Locale.ROOT)
                .replace(SEPARATORS, " ")
                .trim()
    }
}
