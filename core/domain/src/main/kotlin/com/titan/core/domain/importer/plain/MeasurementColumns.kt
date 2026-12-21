package com.titan.core.domain.importer.plain

import com.titan.core.domain.importer.DayMonthOrder
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.RecordReading
import com.titan.core.domain.importer.SourceLengthUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.csv.BodySite
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.DatedRows
import com.titan.core.domain.importer.csv.Figure
import com.titan.core.domain.importer.csv.UnitColumn
import com.titan.core.domain.importer.csv.bodyMeasurement
import com.titan.core.domain.importer.csv.emptyMeasurement
import com.titan.core.domain.importer.csv.figure
import com.titan.core.domain.importer.csv.unitColumn
import com.titan.core.domain.model.BodyMeasurement
import java.util.Locale

/**
 * The format's body measurement file: one row per measurement, `measurement_date` and optionally `measurement_time`,
 * then `weight`, `body_fat`, the nine circumferences Titan records and `notes`.
 */
internal class MeasurementColumns private constructor(
    header: CsvHeader,
    private val context: ImportContext,
    private val weightColumn: UnitColumn<SourceWeightUnit>?,
    private val sites: Map<BodySite, UnitColumn<SourceLengthUnit>>,
) : DatedRows(problem = (listOfNotNull(weightColumn) + sites.values).firstNotNullOfOrNull(UnitColumn<*>::problem)) {

    private val cells = PlainCells(header)

    override fun date(record: List<String>): String? = cells[record, MEASUREMENT_DATE]

    override fun reading(order: DayMonthOrder?): RecordReading =
        object : RecordReading {
            private val measurements = mutableListOf<BodyMeasurement>()
            private var rows = 0

            override val setCount = 0

            override fun read(record: List<String>) {
                rows++
                measurement(record, order)?.let(measurements::add)
            }

            override fun result(): ParseResult =
                if (measurements.isEmpty() && rows > 0) {
                    ParseResult.Malformed("none of the file's $rows rows has a measurement_date that can be read")
                } else {
                    ParseResult.Parsed(ImportedHistory(bodyMeasurements = measurements.toList()))
                }
        }

    /** The measurement [record] holds, or null when its date does not read. */
    private fun measurement(
        record: List<String>,
        order: DayMonthOrder?,
    ): BodyMeasurement? {
        val takenAt = startOf(cells[record, MEASUREMENT_DATE], cells[record, MEASUREMENT_TIME], context.zone, order)
            ?: return null
        val weight = Figure(
            cells[record, weightColumn],
            cells.weight(record, weightColumn, SourceWeightUnit.of(context.unitSystem)),
        )
        val bodyFat = Figure.of(cells[record, BODY_FAT]) { SourceValues.decimal(it.removeSuffix(PERCENT)) }
        val sites = sites.mapValues { (site, column) ->
            Figure.of(cells[record, column]) { text ->
                SourceValues.decimal(text)?.let { figure -> lengthUnit(record, site)?.toMillimetres(figure) }
            }
        }
        if ((sites.values + weight + bodyFat).any(Figure<*>::isUnreadable)) return emptyMeasurement(takenAt)
        return bodyMeasurement(takenAt, weight.value, bodyFat.value, sites.mapValues { (_, figure) -> figure.value })
            .copy(notes = SourceValues.note(cells[record, NOTES]))
    }

    /**
     * The unit [record]'s circumference at [site] is in: its row's `length_unit`, which every circumference on the row
     * is in, else its header's, else the length the user measures a body in. Null when its row names one Titan does not
     * read.
     */
    private fun lengthUnit(
        record: List<String>,
        site: BodySite,
    ): SourceLengthUnit? {
        val label = cells[record, LENGTH_UNIT]
            ?: return sites[site]?.unit ?: SourceLengthUnit.of(context.unitSystem)
        return SourceLengthUnit.parse(label)
    }

    companion object {

        /** [header]'s layout, or null when it is not the format's measurement file. */
        fun of(
            header: CsvHeader,
            context: ImportContext,
        ): MeasurementColumns? =
            if (header.plainColumn(MEASUREMENT_DATE) != null) {
                MeasurementColumns(
                    header = header,
                    context = context,
                    weightColumn = header.unitColumn(WEIGHT, SourceWeightUnit::parse),
                    sites = BodySite.entries.mapNotNull { site ->
                        header.unitColumn(site.name.lowercase(Locale.ROOT), SourceLengthUnit::parse)?.let { site to it }
                    }.toMap(),
                )
            } else {
                null
            }
    }
}

private const val MEASUREMENT_DATE = "measurement_date"
private const val MEASUREMENT_TIME = "measurement_time"
private const val BODY_FAT = "body_fat"
private const val LENGTH_UNIT = "length_unit"
private const val PERCENT = "%"
