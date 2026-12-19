package com.titan.core.domain.importer.stronglifts

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.DatedRows
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.readInTwoPasses

/** Reads the CSV workout history StrongLifts exports, in either of the layouts the app has written. */
class StrongLiftsParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            val reader = CsvReader.open(stream)
            val layout = reader.readHeader()?.let { header ->
                ExerciseRows.of(header, context) ?: WorkoutRows.of(header, context)
            }
            val problem = layout?.problem
            when {
                layout == null -> ParseResult.NotRecognised
                problem != null -> ParseResult.Malformed(problem)
                else -> readInTwoPasses(source, reader, layout, context)
            }
        }
}

/** One of the two layouts a StrongLifts export comes in, as its header describes it. */
internal sealed interface StrongLiftsLayout : DatedRows {

    /** Why no figure in one of the columns can be read, its header naming no unit Titan knows; null when none. */
    val problem: String?
}
