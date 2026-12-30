package com.titan.core.domain.importer.csv

import java.util.Locale

/** A file of several CSV tables, each filed under a marker line that names its section. */
class CsvSections private constructor(
    /** Every section, in file order. */
    val sections: List<CsvSection>,
) {
    /** Every table of every section called [name], matched trimmed and without regard to case. */
    fun tables(name: String): List<CsvTable> {
        val key = name.key()
        return sections.filter { it.name.key() == key }.flatMap(CsvSection::tables)
    }

    companion object {

        private val MARKER = Regex("#{3,}\\s*([^#]*?)\\s*#*")

        /**
         * The name a marker [record] opens a section under, `""` for a marker that closes one, or null when [record] is
         * not a marker at all.
         */
        fun marker(record: List<String>): String? =
            record.singleOrNull()?.trim()?.let(MARKER::matchEntire)?.groupValues?.get(1)

        /**
         * The sections [reader] holds from its next record on, or null when that record is not a marker, or is not CSV
         * at all: a plain table, or a file that is not a table.
         *
         * @param isHeader whether a record inside a section is a header row.
         * @throws MalformedCsvException when a record past the first breaks the CSV.
         */
        fun read(
            reader: CsvReader,
            isHeader: (List<String>) -> Boolean,
        ): CsvSections? {
            val first = try {
                reader.readRecord()
            } catch (_: MalformedCsvException) {
                null
            }
            val opening = first?.let(::marker)?.takeIf(String::isNotEmpty) ?: return null

            val sections = mutableListOf<CsvSection>()
            var section: SectionDraft? = SectionDraft(opening)
            reader.records().forEach { record ->
                val name = marker(record)
                when {
                    name != null -> {
                        section?.let { sections += it.toSection() }
                        section = name.takeIf(String::isNotEmpty)?.let(::SectionDraft)
                    }

                    isHeader(record) -> section?.header(record)

                    else -> section?.row(record)
                }
            }
            section?.let { sections += it.toSection() }
            return CsvSections(sections)
        }

        private fun String.key(): String = trim().lowercase(Locale.ROOT)
    }

    /** A section as it is read, its tables so far. */
    private class SectionDraft(private val name: String) {

        private val tables = mutableListOf<CsvTable>()
        private var header: CsvHeader? = null
        private var rows = mutableListOf<List<String>>()

        fun header(record: List<String>) {
            close()
            header = CsvHeader(record)
        }

        fun row(record: List<String>) {
            if (header != null) rows += PackedRecord(record)
        }

        fun toSection(): CsvSection {
            close()
            return CsvSection(name, tables.toList())
        }

        private fun close() {
            header?.let { tables += CsvTable(it, rows) }
            header = null
            rows = mutableListOf()
        }
    }
}

/**
 * One section of [CsvSections].
 *
 * @property name what its marker named it, trimmed.
 * @property tables its tables, in file order: one per header row, each with the rows after it.
 */
data class CsvSection(
    val name: String,
    val tables: List<CsvTable>,
)

/** One header row of a section, and the rows read by it, in file order. */
class CsvTable(
    val header: CsvHeader,
    val rows: List<List<String>>,
)

/**
 * A record's fields held as one string and the offsets where each ends.
 *
 * Proof: `importer/packed-record-is-its-fields`.
 */
internal class PackedRecord(fields: List<String>) :
    AbstractList<String>(),
    RandomAccess {

    private val text: String = fields.joinToString(separator = "")

    private val ends: IntArray = IntArray(fields.size).also { ends ->
        var end = 0
        fields.forEachIndexed { index, field ->
            end += field.length
            ends[index] = end
        }
    }

    override val size: Int get() = ends.size

    override fun get(index: Int): String {
        if (index !in ends.indices) throw IndexOutOfBoundsException("index $index, size $size")
        return text.substring(if (index == 0) 0 else ends[index - 1], ends[index])
    }
}
