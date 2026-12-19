package com.titan.core.domain.importer.stronglifts

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.csv.readCsv

/** Reads the CSV workout history StrongLifts exports, in either of the layouts the app has written. */
class StrongLiftsParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        readCsv(source, context) { header -> ExerciseRows.of(header, context) ?: WorkoutRows.of(header, context) }
}
