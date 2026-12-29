package com.titan.core.domain.importer.jefit

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.csv.CsvSections
import com.titan.core.domain.importer.csv.MalformedCsvException
import java.util.Locale

/** Reads the account export JEFIT writes from its settings: one CSV file with a section per table. */
class JefitParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            try {
                val sections = CsvSections.read(CsvReader.open(stream, DELIMITER), ::isHeader)
                val jefit = sections?.sections?.any { it.name.uppercase(Locale.ROOT) in JefitSection.ALL } == true
                if (sections == null || !jefit) ParseResult.NotRecognised else read(JefitTables(sections), context)
            } catch (failure: MalformedCsvException) {
                ParseResult.Malformed(failure.message.orEmpty())
            }
        }

    private fun read(
        tables: JefitTables,
        context: ImportContext,
    ): ParseResult {
        val units = JefitUnits.of(tables, context)
        val logs = tables.rows(
            JefitSection.EXERCISE_LOGS,
            JefitColumn.LOGS,
        ).map(::JefitLog)
        val routines = JefitRoutines(tables)
        val notes = tables.rows(JefitSection.NOTES, JefitColumn.NOTE)
        val cardioLogIds = tables.rows(JefitSection.CARDIO_EXERCISE_LOGS, JefitColumn.CARDIO_LOG_ID)
            .mapNotNullTo(HashSet()) { it[JefitColumn.CARDIO_LOG_ID] }
        val exercises = JefitExercises(tables, logs, routines.lines, notes, cardioLogIds)
        val reader = JefitWorkouts(tables, context, exercises, JefitSetReader(units), routines.dayNames, notes)

        val workouts = reader.read(logs)
        val history = ImportedHistory(
            exercises = exercises.library,
            workouts = workouts,
            templates = routines.templates(exercises) { key -> exercises.isCardio(key) || reader.isTimed(key) },
            bodyMeasurements = JefitMeasurements(tables, units, context.zone).read(),
        )
        return when {
            tables.unreadable -> ParseResult.Malformed(
                "no section of the export has a header with the columns JEFIT writes",
            )

            history.isEmpty && logs.isNotEmpty() && reader.placed == 0 ->
                ParseResult.Malformed(
                    "none of the export's ${logs.size} exercise logs names an exercise " +
                        "and has a workout or a date that can be read",
                )

            else -> ParseResult.Parsed(history)
        }
    }

    private companion object {

        /** JEFIT writes commas whatever the phone's locale; the first line, a marker, has none to sniff. */
        const val DELIMITER = ','

        private val COLUMN_NAME = Regex("[A-Za-z_][A-Za-z0-9_]*")

        /** Whether [record] is a header row: two or more fields, each a column name. */
        fun isHeader(record: List<String>): Boolean = record.size > 1 && record.all { COLUMN_NAME.matches(it.trim()) }
    }
}
