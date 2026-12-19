package com.titan.core.domain.importer

import com.titan.core.domain.backup.CappedStream
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.SourceTooLargeException
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.csv.MalformedCsvException
import com.titan.core.domain.model.UnitSystem
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.ZoneId

/** Turns one app's export into an [ImportedHistory]. */
interface HistoryParser {

    /** Reads [source] as this parser's app export, in [context]. */
    fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult
}

/**
 * What a parser needs to know about the device that the file does not say.
 *
 * @property zone the zone a timestamp without one is read in.
 * @property unitSystem the unit a weight or a distance with no unit beside it is read in.
 * @property maxSets the most sets the parse may hold before it gives up with [TooManySetsException].
 */
data class ImportContext(
    val zone: ZoneId,
    val unitSystem: UnitSystem,
    val maxSets: Int = NO_SET_LIMIT,
)

/** A parse that has read more than [limitSets] sets, thrown to stop it before the rest of the file is held as well. */
class TooManySetsException(val limitSets: Int) : RuntimeException("the file holds more than $limitSets sets")

/** Throws [TooManySetsException] when [sets] is past [ImportContext.maxSets]. */
internal fun ImportContext.checkSetCount(sets: Int) {
    if (sets > maxSets) throw TooManySetsException(maxSets)
}

/** What [HistoryParser.parse] answers. */
sealed interface ParseResult {

    /** The file was this parser's format, and this is what it held. */
    data class Parsed(val history: ImportedHistory) : ParseResult

    /** The file is not an export of this parser's app. */
    data object NotRecognised : ParseResult

    /**
     * The file is this parser's format and cannot be read as it.
     *
     * @property reason for a log and a bug report, in English.
     */
    data class Malformed(val reason: String) : ParseResult
}

/** One pass over the rows of a CSV export after its header, building a history as it goes. */
internal interface RecordReading {

    /** How many sets the records read so far hold. */
    val setCount: Int

    /** Takes in one record, already split into fields. */
    fun read(record: List<String>)

    /** What the records read so far amount to. */
    fun result(): ParseResult
}

/**
 * Feeds every record [reader] has left to [this] and answers its [RecordReading.result], or [ParseResult.Malformed]
 * naming the line when the CSV breaks in a way no row can be recovered from.
 *
 * @throws TooManySetsException as soon as the records read hold more than [ImportContext.maxSets] sets.
 */
internal fun RecordReading.readAll(
    reader: CsvReader,
    context: ImportContext,
): ParseResult =
    try {
        reader.records().forEach { record ->
            read(record)
            context.checkSetCount(setCount)
        }
        result()
    } catch (failure: MalformedCsvException) {
        ParseResult.Malformed(failure.message.orEmpty())
    }

/** Rows that cannot be read before every date in the file has been seen. */
internal interface DatedRows {

    /** The cell of [record] that holds its year-last date, or null when it has none. */
    fun date(record: List<String>): String?

    /** A reading of the rows, with their dates read in [order]. */
    fun reading(order: DayMonthOrder?): RecordReading
}

/**
 * Reads [rows] from [source] in two passes: the first, over [first], collects nothing but the order of the dates, and
 * the second reads the rows in that order as they arrive.
 *
 * @param first the reader the parser recognised the file with, positioned after the header.
 */
internal fun readInTwoPasses(
    source: ImportSource,
    first: CsvReader,
    rows: DatedRows,
    context: ImportContext,
): ParseResult {
    val order = try {
        SourceValues.dayMonthOrder(first.records().map(rows::date).asIterable())
    } catch (failure: MalformedCsvException) {
        return ParseResult.Malformed(failure.message.orEmpty())
    }
    return source.open().use { stream ->
        val second = CsvReader.open(stream, first.delimiter)
        second.readRecord()
        rows.reading(order).readAll(second, context)
    }
}

/** The largest file an import from another app will read: 32 MiB. */
const val MAX_SOURCE_BYTES: Long = 32L * 1024 * 1024

/** A set limit that never refuses a history: a set count is an [Int]. */
const val NO_SET_LIMIT: Int = Int.MAX_VALUE

/** The most sets one import will hold: 500,000, about four times `LargeHistoryBenchmarkTest`'s power user. */
const val MAX_IMPORT_SETS: Int = 500_000

/** Runs [this] parser over [source] with every byte counted and every failure typed. */
@Suppress("TooGenericExceptionCaught")
internal fun HistoryParser.parseSafely(
    source: ImportSource,
    context: ImportContext,
    maxBytes: Long,
): ParseOutcome =
    try {
        ParseOutcome.Read(parse(ImportSource { CappedStream(source.open(), maxBytes) }, context))
    } catch (failure: SourceTooLargeException) {
        ParseOutcome.TooLarge(failure.limitBytes)
    } catch (failure: TooManySetsException) {
        ParseOutcome.TooManySets(failure.limitSets)
    } catch (failure: IOException) {
        ParseOutcome.Unreadable(failure.message.orEmpty())
    } catch (failure: CancellationException) {
        throw failure
    } catch (failure: RuntimeException) {
        ParseOutcome.Read(ParseResult.Malformed(failure.message ?: failure::class.java.simpleName))
    }

/** [parseSafely]'s answer: the parser's own, or the reason it never got to give one. */
internal sealed interface ParseOutcome {

    data class Read(val result: ParseResult) : ParseOutcome

    data class TooLarge(val limitBytes: Long) : ParseOutcome

    data class TooManySets(val limitSets: Int) : ParseOutcome

    data class Unreadable(val reason: String) : ParseOutcome
}
