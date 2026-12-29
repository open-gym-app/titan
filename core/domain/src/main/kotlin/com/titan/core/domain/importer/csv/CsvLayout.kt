package com.titan.core.domain.importer.csv

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.DayMonthOrder
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.RecordReading
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.readAll

/**
 * A CSV export as its header describes it.
 *
 * @property problem why no figure in one of its columns can be read, the header naming no unit Titan reads; null when
 *   none.
 */
internal sealed class CsvLayout(val problem: String?) {

    /** Reads the rows of [source], whose header [reader] is past. */
    abstract fun read(
        source: ImportSource,
        reader: CsvReader,
        context: ImportContext,
    ): ParseResult
}

/** A layout whose rows can be read as they arrive. */
internal class OnePass(
    private val reading: RecordReading,
    problem: String? = null,
) : CsvLayout(problem) {

    override fun read(
        source: ImportSource,
        reader: CsvReader,
        context: ImportContext,
    ): ParseResult = reading.readAll(reader, context)
}

/**
 * A layout whose rows cannot be read before every date in the file has been seen. The first pass collects nothing but
 * the order of the dates, and the second reads the rows in that order as they arrive.
 */
internal abstract class DatedRows(problem: String?) : CsvLayout(problem) {

    /** The cell of [record] that holds its year-last date, or null when it has none. */
    abstract fun date(record: List<String>): String?

    /** A reading of the rows, with their dates read in [order]. */
    abstract fun reading(order: DayMonthOrder?): RecordReading

    final override fun read(
        source: ImportSource,
        reader: CsvReader,
        context: ImportContext,
    ): ParseResult {
        val order = try {
            SourceValues.dayMonthOrder(reader.records().map(::date).asIterable())
        } catch (failure: MalformedCsvException) {
            return ParseResult.Malformed(failure.message.orEmpty())
        }
        return source.open().use { stream ->
            val second = CsvReader.open(stream, reader.delimiter)
            second.readRecord()
            reading(order).readAll(second, context)
        }
    }
}

/** Reads [source] in the layout [layoutOf] finds in its header, or answers [ParseResult.NotRecognised] for null. */
internal fun readCsv(
    source: ImportSource,
    context: ImportContext,
    layoutOf: (CsvHeader) -> CsvLayout?,
): ParseResult =
    source.open().use { stream ->
        val reader = CsvReader.open(stream)
        val layout = reader.readHeader()?.let(layoutOf) ?: return ParseResult.NotRecognised
        layout.problem?.let(ParseResult::Malformed) ?: layout.read(source, reader, context)
    }
