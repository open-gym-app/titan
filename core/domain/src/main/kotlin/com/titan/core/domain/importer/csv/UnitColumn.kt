package com.titan.core.domain.importer.csv

import com.titan.core.domain.importer.SourceValues

/**
 * A column of figures.
 *
 * @property unit the unit its header names, or null when it names none Titan reads.
 * @param label what its header says where a unit goes, or null when it says nothing there.
 */
internal class UnitColumn<U : Any>(
    val name: String,
    val unit: U?,
    private val label: String? = null,
) {
    constructor(column: QualifiedColumn, parse: (String) -> U?) :
        this(column.name, column.qualifier?.let(parse), column.qualifier)

    /** Why no figure under it can be read — its header names a unit that is none — or null. */
    val problem: String? get() = if (label != null && unit == null) unreadableUnit(name) else null
}

/** The reason a file is refused when the header of [column] names no unit Titan reads. */
internal fun unreadableUnit(column: String): String = "the column \"$column\" is not in a unit Titan reads"

/** Every `name_unit` column for [name] whose unit [parse] reads, in header order. */
internal fun <U : Any> CsvHeader.unitColumns(
    name: String,
    parse: (String) -> U?,
): List<UnitColumn<U>> = suffixed(name).map { UnitColumn(it, parse) }.filter { it.unit != null }

/**
 * The column holding [name]'s figures, as `name`, `name (unit)` or `name_unit`, with the unit its header names; null
 * when the header has none.
 */
internal fun <U : Any> CsvHeader.unitColumn(
    name: String,
    parse: (String) -> U?,
): UnitColumn<U>? = qualified(name)?.let { UnitColumn(it, parse) } ?: unitColumns(name, parse).firstOrNull()

/** A figure: its cell as written, and what it reads as, or null. */
internal class Figure<T : Any>(
    private val text: String?,
    val value: T?,
) {
    val isBlank: Boolean get() = text == null

    /** Whether the cell says something that is not a figure. */
    val isUnreadable: Boolean get() = SourceValues.isUnread(text, value)

    companion object {

        fun <T : Any> of(
            text: String?,
            read: (String) -> T?,
        ): Figure<T> = Figure(text, text?.let(read))
    }
}

/** [record]'s figure from the first of [columns] that has one, as [convert] reads it in that column's unit. */
internal fun <U : Any> CsvHeader.figure(
    record: List<String>,
    columns: List<UnitColumn<U>>,
    convert: (Double, U?) -> Long,
): Figure<Long> {
    val column = columns.firstOrNull { this[record, it.name] != null }
    return Figure.of(column?.let { this[record, it.name] }) { text ->
        SourceValues.decimal(text)?.let { convert(it, column?.unit) }
    }
}
