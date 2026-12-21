package com.titan.core.ui.chart

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where a chart's marks fall, and which mark a thumb lands on. */
class ChartGeometryTest {

    private val size = Size(width = 300f, height = 100f)

    /** Four marks. */
    private val entries = listOf(1f, 2f, 3f, 4f)

    @Test
    fun `a series runs left to right, and its marks are mirrors of each other`() {
        val ltr = geometry(ChartScale.BAR, LayoutDirection.Ltr)
        val rtl = geometry(ChartScale.BAR, LayoutDirection.Rtl)

        entries.indices.forEach { index ->
            assertEquals(
                "mark $index should be reflected across the middle of the plot",
                size.width - ltr.x(index),
                rtl.x(index),
                TOLERANCE,
            )
        }
    }

    @Test
    fun `the newest mark of a mirrored line sits at the start of the reading order`() {
        val ltr = geometry(ChartScale.LINE, LayoutDirection.Ltr)
        val rtl = geometry(ChartScale.LINE, LayoutDirection.Rtl)

        assertEquals(INSET, ltr.x(0), TOLERANCE)
        assertEquals(size.width - INSET, rtl.x(0), TOLERANCE)
        assertEquals(size.width - INSET, ltr.x(entries.lastIndex), TOLERANCE)
        assertEquals(INSET, rtl.x(entries.lastIndex), TOLERANCE)
    }

    @Test
    fun `a thumb lands on the mark it was put on, whichever way the layout runs`() {
        listOf(ChartScale.LINE, ChartScale.BAR).forEach { scale ->
            listOf(LayoutDirection.Ltr, LayoutDirection.Rtl).forEach { direction ->
                val geometry = geometry(scale, direction)

                entries.indices.forEach { index ->
                    assertEquals(
                        "$scale in $direction: a tap on mark $index resolved elsewhere",
                        index,
                        geometry.nearestIndex(geometry.x(index)),
                    )
                }
            }
        }
    }

    @Test
    fun `the vertical band is untouched by the reading direction`() {
        val ltr = geometry(ChartScale.BAR, LayoutDirection.Ltr)
        val rtl = geometry(ChartScale.BAR, LayoutDirection.Rtl)

        entries.forEach { value -> assertEquals(ltr.y(value), rtl.y(value), TOLERANCE) }
    }

    private fun geometry(
        scale: ChartScale,
        layoutDirection: LayoutDirection,
    ): ChartGeometry =
        ChartGeometry(
            scale = scale,
            stats = ChartStats(entries.mapIndexed { index, value -> chartEntry(index, value) }),
            count = entries.size,
            size = size,
            inset = if (scale == ChartScale.LINE) INSET else 0f,
            layoutDirection = layoutDirection,
        )

    private fun chartEntry(
        index: Int,
        value: Float,
    ): ChartEntry =
        ChartEntry(
            value = value,
            label = "m$index",
            formattedValue = value.toString(),
        )

    private companion object {
        /** A line's inset, in the pixels the geometry works in. */
        const val INSET = 6f
        const val TOLERANCE = 0.001f
    }
}
