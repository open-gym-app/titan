package com.titan.core.domain.importer

import com.titan.core.domain.importer.fitbod.FitbodParser
import com.titan.core.domain.importer.fitnotes.FitNotesParser
import com.titan.core.domain.importer.hevy.HevyParser
import com.titan.core.domain.importer.jefit.JefitParser
import com.titan.core.domain.importer.plain.PlainCsvParser
import com.titan.core.domain.importer.strong.StrongParser
import com.titan.core.domain.importer.stronglifts.StrongLiftsParser

/** An app a training history can be imported from: one entry per [HistoryParser] the app ships. */
enum class HistoryImportSource {

    /** Strong's workout export. */
    STRONG,

    /** Hevy's workout export and its separate body measurement export. */
    HEVY,

    /** FitNotes' two spreadsheet exports. */
    FITNOTES,

    /** JEFIT's account export: workouts, routines, body stats and custom exercises in one file. */
    JEFIT,

    /** Fitbod's `WorkoutExport.csv`. */
    FITBOD,

    /** StrongLifts' CSV export, in either of the layouts the app has written. */
    STRONGLIFTS,

    /** The CSV format Titan defines itself, for every other app and for spreadsheets. */
    PLAIN_CSV,
}

/** Which parser reads an export of each [HistoryImportSource]. */
fun interface HistoryParsers {

    /** A parser for [source]'s exports. */
    fun parserFor(source: HistoryImportSource): HistoryParser

    companion object {

        /** Every source, read by the parser written for it. */
        val SUPPORTED: HistoryParsers = HistoryParsers { source ->
            when (source) {
                HistoryImportSource.STRONG -> StrongParser()
                HistoryImportSource.HEVY -> HevyParser()
                HistoryImportSource.FITNOTES -> FitNotesParser()
                HistoryImportSource.JEFIT -> JefitParser()
                HistoryImportSource.FITBOD -> FitbodParser()
                HistoryImportSource.STRONGLIFTS -> StrongLiftsParser()
                HistoryImportSource.PLAIN_CSV -> PlainCsvParser()
            }
        }
    }
}
