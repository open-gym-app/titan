@file:Suppress("MagicNumber")

package com.titan.core.ui.chart

import kotlin.math.roundToInt

/** Twelve weeks of volume climbing with a plateau in the middle of it. */
internal fun previewRising(): List<ChartEntry> =
    listOf(
        entry(40f, "Feb", "40,200 kg"),
        entry(55f, "Feb", "55,100 kg"),
        entry(48f, "Feb", "48,400 kg"),
        entry(62f, "Feb", "62,000 kg"),
        entry(58f, "Mar", "58,700 kg"),
        entry(72f, "Mar", "72,300 kg"),
        entry(68f, "Mar", "68,900 kg"),
        entry(80f, "Mar", "80,100 kg"),
        entry(76f, "Apr", "76,500 kg"),
        entry(88f, "Apr", "88,200 kg"),
        entry(92f, "Apr", "92,800 kg"),
        entry(108f, "Apr", "108,400 kg"),
    )

/** Eight weeks that lifted exactly the same amount. */
internal fun previewFlat(): List<ChartEntry> =
    List(FLAT_WEEKS) { index ->
        entry(80f, if (index < FLAT_WEEKS / 2) "Mar" else "Apr", "80.0 kg")
    }

/** One session logged, which is a figure. */
internal fun previewSinglePoint(): List<ChartEntry> = listOf(entry(92f, "Apr", "92 kg"))

/** Volume per session, with one week clearly the heaviest. */
internal fun previewPeaked(): List<ChartEntry> =
    listOf(
        entry(8f, "Feb", "8,100 kg"),
        entry(10f, "Feb", "10,400 kg"),
        entry(9f, "Feb", "9,200 kg"),
        entry(12f, "Mar", "12,600 kg"),
        entry(11f, "Mar", "11,300 kg"),
        entry(16f, "Mar", "16,800 kg"),
        entry(13f, "Apr", "13,500 kg"),
        entry(14f, "Apr", "14,100 kg"),
    )

/** A fortnight off: present as the zeroes it. */
internal fun previewZeroed(): List<ChartEntry> =
    List(FLAT_WEEKS) { index ->
        entry(0f, if (index < FLAT_WEEKS / 2) "Mar" else "Apr", "0 kg")
    }

/** The formatter a preview hands its value axis. */
internal fun previewFormat(value: Float): String = "%,d".format(value.roundToInt() * 1_000)

private fun entry(
    value: Float,
    label: String,
    formatted: String,
) = ChartEntry(value = value, label = label, formattedValue = formatted)

private const val FLAT_WEEKS = 8
