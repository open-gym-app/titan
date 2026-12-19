package com.titan.core.domain.importer.plain

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.DatedRows
import com.titan.core.domain.importer.DayMonthOrder
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.WeightFigure
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.readInTwoPasses
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/**
 * Reads Titan's own CSV import format: the file a user writes, or converts a spreadsheet or another app's export into,
 * when Titan has no parser for the app their history is in.
 */
class PlainCsvParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            val reader = CsvReader.open(stream)
            val layout = reader.readHeader()?.let { header ->
                val canonical = CsvHeader(header.columns.map(::canonicalColumn))
                WorkoutColumns.of(canonical, context) ?: MeasurementColumns.of(canonical, context)
            }
            val problem = layout?.problem
            when {
                layout == null -> ParseResult.NotRecognised
                problem != null -> ParseResult.Malformed(problem)
                else -> readInTwoPasses(source, reader, layout, context)
            }
        }
}

/** One of the two kinds of file the format has, as its header describes it. */
internal sealed interface PlainCsvLayout : DatedRows {

    /** Why no figure in one of the columns can be read, its header naming no unit Titan reads; null when none. */
    val problem: String?
}

/**
 * [column] as the format names it: lower case, with every run of anything but letters and digits one underscore, and a
 * trailing parenthesis kept apart — `Weight (KG)` is `weight (KG)`, `Workout Date` is `workout_date`, `Avg.
 */
internal fun canonicalColumn(column: String): String {
    val match = QUALIFIED_COLUMN.matchEntire(column.trim())
    val name = (match?.groupValues?.get(1) ?: column)
        .lowercase(Locale.ROOT)
        .replace(NAME_SEPARATORS, "_")
        .trim('_')
    return match?.let { "$name (${it.groupValues[2].trim()})" } ?: name
}

/** A name and what its last parentheses hold. */
private val QUALIFIED_COLUMN = Regex("(.*)\\(([^()]*)\\)")
private val NAME_SEPARATORS = Regex("[^\\p{L}\\p{N}]+")

/**
 * A figure's column, and the unit its header names.
 *
 * @property name the column's name, as [CsvHeader.get] reads it.
 * @property unit the unit its header names, or null when it names none or names one [unit] could not read.
 * @property label what its header named the unit, or null when it named none.
 */
internal class UnitColumn<U : Any>(
    val name: String,
    val unit: U?,
    private val label: String?,
) {
    /** Why no figure under it can be read — its header names a unit that is none — or null. */
    val problem: String?
        get() = if (label != null && unit == null) "the column \"$name\" is not in a unit Titan reads" else null
}

/**
 * The column holding [name]'s figures, as `name`, `name (unit)` or `name_unit`, with the unit its header names; null
 * when the header has none.
 */
internal fun <U : Any> CsvHeader.unitColumn(
    name: String,
    parse: (String) -> U?,
): UnitColumn<U>? {
    qualified(name)?.let { column -> return UnitColumn(column.name, column.qualifier?.let(parse), column.qualifier) }
    return suffixed(name).firstNotNullOfOrNull { column ->
        column.qualifier?.let(parse)?.let { unit -> UnitColumn(column.name, unit, column.qualifier) }
    }
}

/** The column called [name], with or without a parenthesis after it, which is ignored; null when the header has none. */
internal fun CsvHeader.plainColumn(name: String): String? = qualified(name)?.name

/** A record's cells by the name the format gives their column, each column looked up once. */
internal class PlainCells(private val header: CsvHeader) {

    private val columns = HashMap<String, String?>()

    /** [record]'s value in the column [plainColumn] finds for [name], as [CsvHeader.get] reads it. */
    operator fun get(
        record: List<String>,
        name: String,
    ): String? {
        val column = if (name in columns) columns[name] else header.plainColumn(name).also { columns[name] = it }
        return column?.let { header[record, it] }
    }

    /** [record]'s value in [column], or null when the header has none. */
    operator fun get(
        record: List<String>,
        column: UnitColumn<*>?,
    ): String? = column?.let { header[record, it.name] }

    /**
     * [record]'s weight in [column], in milligrams: in the unit its cell names, else its row's `weight_unit`, else
     * [column]'s header's, else [fallback]. Null when it is blank or not a number, or when its row names a unit Titan
     * does not read.
     */
    fun weight(
        record: List<String>,
        column: UnitColumn<SourceWeightUnit>?,
        fallback: SourceWeightUnit,
    ): Long? {
        val figure = WeightFigure.parse(this[record, column]) ?: return null
        val unit = figure.unit ?: when (val label = this[record, WEIGHT_UNIT]) {
            null -> column?.unit ?: fallback
            else -> SourceWeightUnit.parse(label)
        }
        return unit?.let(figure::milligrams)
    }
}

/**
 * When a workout started, or a measurement was taken, from its row's [date] and [time] cells, in epoch milliseconds;
 * null when they do not read.
 */
internal fun startOf(
    date: String?,
    time: String?,
    zone: ZoneId,
    order: DayMonthOrder?,
): Long? {
    if (date == null) return null
    val day = date.substringBefore(' ').substringBefore('T')
    return when {
        time != null -> SourceValues.localDateAt(day, time, zone, order)

        SourceValues.timeOfDay(date.removePrefix(day).trimStart(' ', 'T')) == LocalTime.MIDNIGHT ->
            SourceValues.localDateAtNoon(day, zone, order)

        else -> SourceValues.localDateTime(date, zone, order) ?: SourceValues.localDateAtNoon(date, zone, order)
    }
}
