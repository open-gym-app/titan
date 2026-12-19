package com.titan.core.domain.importer.jefit

import com.titan.core.domain.importer.ImportedTemplate
import com.titan.core.domain.importer.ImportedTemplateExercise
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.model.PlannedSet
import kotlin.math.roundToInt

/** Turns the ROUTINES section into templates. */
internal class JefitRoutines(tables: JefitTables) {

    private val routines = tables.rows(JefitSection.ROUTINES, JefitColumn.ID, JefitColumn.NAME)
        .filterNot { it.has(JefitColumn.PACKAGE) || it.has(JefitColumn.DAY) }
    private val days = tables.rows(JefitSection.ROUTINES, JefitColumn.PACKAGE, JefitColumn.ID, JefitColumn.NAME)

    /** The exercises of every day, in file order. */
    val lines: List<JefitRow> = tables.rows(JefitSection.ROUTINES, JefitColumn.DAY)

    /** Every day's name, by its `_id`. */
    val dayNames: Map<String, String> = buildMap {
        days.forEach { day ->
            val id = day[JefitColumn.ID]
            val name = day[JefitColumn.NAME]
            if (id != null && name != null) put(id, name)
        }
    }

    /**
     * The templates the routines' days make, with [exercises] resolving each line's exercise and [isTimed] saying which
     * exercises are planned in time.
     */
    fun templates(
        exercises: JefitExercises,
        isTimed: (JefitExerciseKey) -> Boolean,
    ): List<ImportedTemplate> {
        val routineNames = routines.associate { it[JefitColumn.ID] to it[JefitColumn.NAME] }
        val daysPerRoutine = days.groupingBy { it[JefitColumn.PACKAGE] }.eachCount()
        val linesByDay = lines.sortedByOnce { it.whole(JefitColumn.SORT) ?: Long.MAX_VALUE }
            .groupBy { it[JefitColumn.DAY] }

        return days.mapNotNull { day ->
            val dayLines = linesByDay[day[JefitColumn.ID]].orEmpty()
            if (dayLines.isEmpty()) return@mapNotNull null
            val routine = day[JefitColumn.PACKAGE]
            val groups = HashMap<String, Int>()
            ImportedTemplate(
                name = name(routineNames[routine], day[JefitColumn.NAME], (daysPerRoutine[routine] ?: 0) > 1),
                exercises = dayLines.mapNotNull { line ->
                    exercises.routineKey(line)?.let { key ->
                        ImportedTemplateExercise(
                            exercise = exercises[key],
                            sets = plannedSets(line, isTimed(key)),
                            supersetGroup = line[JefitColumn.SUPERSET]
                                ?.takeUnless { it == NO_SUPERSET }
                                ?.let { groups.getOrPut(it) { groups.size } },
                        )
                    }
                },
            )
        }
    }

    /** "Routine - Day", or the routine's name alone when it has [severalDays] false. */
    private fun name(
        routine: String?,
        day: String?,
        severalDays: Boolean,
    ): String =
        when {
            routine == null -> day.orEmpty()
            day == null || !severalDays -> routine
            else -> "$routine - $day"
        }

    private fun plannedSets(
        line: JefitRow,
        timed: Boolean,
    ): List<PlannedSet> {
        val reps = line[JefitColumn.TARGET_REPS]?.split(',')
            ?.take(MAX_PLANNED_SETS)
            ?.map { SourceValues.decimal(it)?.roundToInt()?.takeIf { reps -> reps > 0 } }
            .orEmpty()
        val count = line.whole(JefitColumn.SET_COUNT)?.takeIf { it in 1..MAX_PLANNED_SETS }?.toInt() ?: reps.size
        val duration = plannedSeconds(line).takeIf { timed }
        return List(count) { index ->
            PlannedSet(reps = (reps.getOrNull(index) ?: reps.lastOrNull()).takeUnless { timed }, duration = duration)
        }
    }

    /** The interval timer [line] runs each set against, in seconds, or null when it runs none. */
    private fun plannedSeconds(line: JefitRow): Long? {
        val enabled = line[JefitColumn.INTERVAL_ENABLED]?.let { it != DISABLED } ?: true
        val time = line.whole(JefitColumn.INTERVAL_TIME)?.takeIf { enabled && it > 0 } ?: return null
        val unit = line[JefitColumn.INTERVAL_UNIT] ?: return time
        return SourceDurationUnit.parse(unit)?.toSeconds(time.toDouble())?.takeIf { it < Long.MAX_VALUE }
    }

    private companion object {

        /** No plan has a hundred sets of one exercise. */
        const val MAX_PLANNED_SETS = 100

        const val NO_SUPERSET = "0"
        const val DISABLED = "0"
    }
}
