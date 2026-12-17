package com.titan.core.ui.component.titan

import com.titan.core.domain.model.GearSlot
import kotlin.math.abs

/**
 * The gear, fitted to one form's body.
 *
 * Every piece of gear is drawn for the dumbbell: [TITAN_GEAR_BEHIND], [TITAN_GEAR_FRONT], and the
 * headband, shades and crown of [TITAN_SPRITE]. A form is another body, smaller or larger, its
 * eyes and neck elsewhere, with ears or horns above its skull. So each piece is carried onto the
 * part of the form's body its slot ([GEAR_SLOT_OF_PART]) names, measured from the form's own pixels:
 *
 * - **Head**: onto the top of the skull, between any ears, horns or eyes standing over it; the
 *   headband spans the head above the face.
 * - **Eyes**: each lens (or patch, or monocle) onto its eye, the arms out to the face's edges.
 * - **Neck**: under the mouth, across the body there, what hangs at the middle kept whole; the
 *   scarf's tail kept at its right end.
 * - **Back**: behind the torso, from under the skull to the feet; what reaches past the body (a
 *   wing, a tank, a mat's end) as far past it, but never into the band above the skull, across
 *   the head ([hatBand]), where hats sit.
 * - **Hands**: onto the body's two sides, halfway down. Chalk and wraps go row by row, onto each
 *   row's own sides; what is held (gloves, a shaker, a kettlebell) is kept whole.
 *
 * A piece is carried by a [Warp] of its columns and one of its rows: each pixel's first and last
 * column (and row) go through it, so a piece keeps its drawing while its parts move apart or
 * together. The layers stay under the same groups as the head, so every pose still moves them
 * with the body.
 */
internal class FormGear(art: TitanFormArt) {

    private val body = FormBody(
        head = art.pixels(SpritePart.HEAD),
        brows = art.pixels(SpritePart.BROW),
        eyes = art.pixels(SpritePart.EYE),
        smile = art.pixels(SpritePart.SMILE),
    )

    /**
     * Where hats sit: the rows above the skull's top, across the head's columns on that row. Ears
     * and horns stand in it; a back piece, drawn behind the body, must show nothing there.
     */
    val hatBand: HatBand get() = HatBand(columns = body.row(body.skull), rows = 0 until body.skull)

    /** What is worn on the back, fitted: drawn under the form. */
    val behind: SpriteNode by lazy { TITAN_GEAR_BEHIND.fitted() }

    /** What is worn on the head, the neck and the hands, fitted: drawn over the form. */
    val front: SpriteNode by lazy { TITAN_GEAR_FRONT.fitted() }

    /**
     * [part]'s pixels on this form, for a piece of gear; null for a part that is not gear, which
     * the form moves by its own anchors.
     */
    fun fit(
        part: SpritePart,
        pixels: List<SpritePixel>,
    ): List<SpritePixel>? =
        if (part in ROW_BY_ROW) {
            // A body's sides move from row to row: each pixel of chalk goes onto its own row's.
            val rows = Warp.shift(body.middle - MIDDLE)
            pixels.mapNotNull { it.warped(onTheSides(body.row(rows.map(it.y))), rows) }
        } else {
            warps(part)?.let { (columns, rows) ->
                val fitted = pixels.mapNotNull { it.warped(columns, rows) }
                when {
                    part in OVER_THE_EYES -> fitted.mapNotNull(::onTheBrow)
                    GEAR_SLOT_OF_PART[part] == GearSlot.BACK -> fitted.flatMap(::offTheHead)
                    else -> fitted
                }
            }
        }

    /**
     * [pixel] of a back piece, cut out of the [hatBand]: carried onto a body narrower than its
     * head, a wing's tip would rise over the skull beside the horns. What is beside the band, or
     * under it, is kept.
     */
    private fun offTheHead(pixel: SpritePixel): List<SpritePixel> {
        val band = hatBand
        val bottom = pixel.y + pixel.height
        val right = pixel.x + pixel.width
        if (pixel.y > band.rows.last || right <= band.columns.first || pixel.x > band.columns.last) {
            return listOf(pixel)
        }
        val above = minOf(bottom, band.rows.last + 1)
        val beside = listOf(
            pixel.x until minOf(right, band.columns.first),
            maxOf(pixel.x, band.columns.last + 1) until right,
        )
            .filterNot { it.isEmpty() }
            .map { px(it.first, pixel.y, it.last - it.first + 1, above - pixel.y, pixel.ink) }
        val under = listOfNotNull(
            px(pixel.x, above, pixel.width, bottom - above, pixel.ink).takeIf { bottom > above },
        )
        return beside + under
    }

    /** [pixel], cut to its row of the head when it is over the eyes: a strap across a narrow brow. */
    private fun onTheBrow(pixel: SpritePixel): SpritePixel? {
        if (pixel.y >= body.eye) return pixel
        val head = body.row(pixel.y)
        val left = maxOf(pixel.x, head.first)
        val right = minOf(pixel.x + pixel.width - 1, head.last)
        return if (right < left) null else px(left, pixel.y, right - left + 1, pixel.height, pixel.ink)
    }

    private fun SpriteNode.fitted(): SpriteNode =
        SpriteNode(part, alpha, fit(part, pixels) ?: pixels, children.map { it.fitted() })

    private fun warps(part: SpritePart): Pair<Warp, Warp>? =
        when (part) {
            SpritePart.HEADBAND -> {
                // Across the forehead; a head with none, its face on its top row, wears it on the
                // first row there clear of the eyes.
                val band = if (body.faceTop > body.skull + 1) {
                    minOf(body.skull + BAND_BELOW_SKULL, body.faceTop - 1)
                } else {
                    generateSequence(body.skull) { it + 1 }.first { it !in body.eyeRows }
                }
                spanning(body.row(band)) to Warp.shift(band - BAND_BELOW_SKULL - SKULL)
            }

            SpritePart.SCARF -> spanning(body.across(body.neck, body.neck + 1)) to Warp.shift(body.neck - NECK)

            else -> GEAR_SLOT_OF_PART[part]?.let(::warps)
        }

    private fun warps(slot: GearSlot): Pair<Warp, Warp> =
        when (slot) {
            GearSlot.HEAD -> Warp.NONE to Warp.shift(body.skull - SKULL)

            GearSlot.EYES -> lenses() to Warp.shift(body.eye - EYE_ROW)

            GearSlot.NECK -> hanging(body.across(body.neck, body.neck + 1)) to Warp.shift(body.neck - NECK)

            GearSlot.BACK -> {
                val torso = body.row(body.middle)
                Warp.of(BODY_LEFT to torso.first, BODY_RIGHT to torso.last) to
                    Warp.of(CAPE_TOP to body.skull + CAPE_BELOW_SKULL, CAPE_HEM to minOf(CAPE_HEM, body.bottom + 2))
            }

            GearSlot.HANDS -> onTheSides(body.row(body.middle)) to Warp.shift(body.middle - MIDDLE)
        }

    /** The dumbbell's plates onto a body's [sides], as far into each. */
    private fun onTheSides(sides: IntRange): Warp =
        Warp.of(
            BODY_LEFT to sides.first,
            BODY_LEFT + PLATE to sides.first + PLATE,
            BODY_RIGHT - PLATE to sides.last - PLATE,
            BODY_RIGHT to sides.last,
        )

    /** A band across [row], inside its outline, its right end (a knot, a tail) kept as drawn. */
    private fun spanning(row: IntRange): Warp =
        Warp.of(
            BAND_LEFT to row.first + 1,
            BAND_RIGHT - BAND_END to row.last - 1 - BAND_END,
            BAND_RIGHT to row.last - 1,
        )

    /**
     * A band across [row], inside its outline, what hangs at the dumbbell's middle (a point, a
     * pendant, a whistle, a medal) kept whole at the row's.
     */
    private fun hanging(row: IntRange): Warp {
        val middle = (row.first + row.last + 1) / 2 - HANGING.count() / 2
        return Warp.of(
            BAND_LEFT to row.first + 1,
            HANGING.first to middle,
            HANGING.last to middle + HANGING.last - HANGING.first,
            BAND_RIGHT to row.last - 1,
        )
    }

    /** Each lens over its eye, the bridge between them, the arms out to the face's edges. */
    private fun lenses(): Warp {
        val face = body.across(body.eye, body.eye + 2)
        val onTheFace = { x: Int -> x.coerceIn(face) }
        return Warp.of(
            BAND_LEFT to face.first + 1,
            LEFT_LENS.first to onTheFace(body.leftEye.first - LENS_MARGIN),
            LEFT_LENS.last to onTheFace(body.leftEye.last + LENS_MARGIN),
            RIGHT_LENS.first to onTheFace(body.rightEye.first - LENS_MARGIN),
            RIGHT_LENS.last to onTheFace(body.rightEye.last + LENS_MARGIN),
            BAND_RIGHT to minOf(face.last - 1, onTheFace(body.rightEye.last + LENS_MARGIN)).coerceAtLeast(face.first),
        )
    }

    private companion object {
        /** The dumbbell's anchors, which the gear is drawn on. */
        const val SKULL = 15
        const val EYE_ROW = 22
        const val NECK = 27
        const val MIDDLE = 23
        const val BODY_LEFT = 16
        const val BODY_RIGHT = 47

        /** The headband's row under the skull's top. */
        const val BAND_BELOW_SKULL = 4

        /** A band's ends on the dumbbell, and how much of its right end is drawn rigid. */
        const val BAND_LEFT = 20
        const val BAND_RIGHT = 43
        const val BAND_END = 6

        /** The shades' lenses on the dumbbell, each its eye and this much either side. */
        val LEFT_LENS = 25..30
        val RIGHT_LENS = 33..38
        const val LENS_MARGIN = 2

        /** The cape's top, under the skull, and its hem above the feet. */
        const val CAPE_TOP = 19
        const val CAPE_BELOW_SKULL = 4
        const val CAPE_HEM = 33

        /** The dumbbell's middle columns, under the mouth: what hangs there is kept whole. */
        val HANGING = 28..35

        /** What is worn on the eyes, which goes no wider than the head where it crosses the brow. */
        val OVER_THE_EYES = GEAR_SLOT_OF_PART.filterValues { it == GearSlot.EYES }.keys

        /** What is fitted row by row, each pixel onto its own row's sides: dust, not a held thing. */
        val ROW_BY_ROW = setOf(SpritePart.CHALK, SpritePart.WRAPS)

        /** How wide the plates are that the chalk is on: a form's chalk is as far into its side. */
        const val PLATE = 3
    }
}

/**
 * A form's body, measured from its pixels: its [HEAD] part, the whole body bar the legs, with its
 * face's brows, eyes and smile drawn into it.
 */
private class FormBody(
    head: List<SpritePixel>,
    brows: List<SpritePixel>,
    eyes: List<SpritePixel>,
    smile: List<SpritePixel>,
) {
    /** Each row's drawn columns: the head's and its face's, which fill the head's holes. */
    private val cells: Map<Int, Set<Int>> =
        (head + brows + eyes + smile)
            .flatMap { pixel ->
                (pixel.y until pixel.y + pixel.height).flatMap { y -> pixel.columns().map { y to it } }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, columns) -> columns.toSet() }

    /** The body's last row that is at least half as wide as its widest: its tapered tip aside. */
    val bottom: Int = cells.keys.maxOf(::width).let { widest -> cells.keys.filter { width(it) * 2 >= widest }.max() }

    /** The face's top row: its brows', or its eyes'. */
    val faceTop: Int = (brows + eyes).minOf { it.y }

    /**
     * The skull's top: from the face up, the last row drawn right across the middle columns. Ears,
     * horns, antennae and eyes standing over the head on either side leave the middle open, and
     * what a titan holds over its head stands apart from it. A face not drawn across the middle
     * has the first row that is.
     */
    val skull: Int =
        if (acrossTheMiddle(faceTop)) {
            generateSequence(faceTop) { it - 1 }.takeWhile(::acrossTheMiddle).last()
        } else {
            cells.keys.sorted().firstOrNull(::acrossTheMiddle) ?: cells.keys.min()
        }

    /** The eyes' top and bottom rows, and each eye's columns, left and right of the middle. */
    val eye: Int = eyes.minOf { it.y }
    val eyesBottom: Int = eyes.maxOf { it.y + it.height - 1 }
    val eyeRows: IntRange = eye..eyesBottom
    val leftEye: IntRange = columns(eyes.filter { it.x + it.width - 1 < CENTRE })
    val rightEye: IntRange = columns(eyes.filter { it.x >= CENTRE })

    /**
     * The row under the mouth, kept inside the body with its band's two rows; but never over the
     * eyes, for a face at the foot of its body.
     */
    val neck: Int =
        maxOf(minOf(smile.maxOfOrNull { it.y + it.height } ?: (eye + EYE_TO_NECK), bottom - 1), eyesBottom + 1)

    /** Halfway down, from the skull to the bottom. */
    val middle: Int = (skull + bottom) / 2

    /** [y]'s first and last column, or the nearest drawn row's. */
    fun row(y: Int): IntRange =
        (cells[y] ?: cells.getValue(cells.keys.minBy { abs(it - y) })).let { it.min()..it.max() }

    /** The columns rows [from] to [to] all span: what a piece across them may cover. */
    fun across(
        from: Int,
        to: Int,
    ): IntRange =
        (from..to).map(
            ::row,
        ).let { rows -> rows.maxOf { it.first }..rows.minOf { it.last } }.takeUnless { it.isEmpty() }
            ?: row(from)

    private fun width(y: Int): Int = row(y).let { it.last - it.first + 1 }

    private fun acrossTheMiddle(y: Int): Boolean = cells[y]?.containsAll(MIDDLE_COLUMNS.toList()) == true

    private fun SpritePixel.columns() = x until x + width

    private fun columns(pixels: List<SpritePixel>): IntRange =
        if (pixels.isEmpty()) CENTRE..CENTRE else pixels.minOf { it.x }..pixels.maxOf { it.x + it.width - 1 }

    private companion object {
        const val CENTRE = 32
        const val EYE_TO_NECK = 5

        /** The columns either side of the middle that a skull's top is drawn across. */
        val MIDDLE_COLUMNS = 30..33
    }
}

/** A form's band above its skull, in the grid's columns and rows, before any pose moves it. */
internal data class HatBand(
    val columns: IntRange,
    val rows: IntRange,
)

/**
 * A piecewise-linear map of columns (or rows): each point, the dumbbell's coordinate to the
 * form's, linear between them and shifted as the nearest one beyond. Targets never step back, so
 * a piece's parts never cross.
 */
internal class Warp private constructor(private val points: List<Pair<Int, Int>>) {

    fun map(value: Int): Int {
        val (firstFrom, firstTo) = points.first()
        val (lastFrom, lastTo) = points.last()
        return when {
            value <= firstFrom -> value + firstTo - firstFrom

            value >= lastFrom -> value + lastTo - lastFrom

            else -> {
                val (from, to) = points.zipWithNext().first { (_, b) -> value <= b.first }
                val span = to.first - from.first
                from.second + Math.floorDiv((value - from.first) * (to.second - from.second) + span / 2, span)
            }
        }
    }

    companion object {
        val NONE = Warp(listOf(0 to 0))

        fun shift(by: Int): Warp = Warp(listOf(0 to by))

        fun of(vararg points: Pair<Int, Int>): Warp = Warp(points.toList().runningReduce(::forward))

        /** [point], its target held at least as far as [previous]'s. */
        private fun forward(
            previous: Pair<Int, Int>,
            point: Pair<Int, Int>,
        ): Pair<Int, Int> = point.first to maxOf(point.second, previous.second)
    }
}

/** This pixel with its first and last column and row carried by [columns] and [rows]. */
private fun SpritePixel.warped(
    columns: Warp,
    rows: Warp,
): SpritePixel? {
    val left = columns.map(x)
    val right = columns.map(x + width - 1)
    val top = rows.map(y)
    val bottom = rows.map(y + height - 1)
    return if (right < left || bottom < top) null else px(left, top, right - left + 1, bottom - top + 1, ink)
}
