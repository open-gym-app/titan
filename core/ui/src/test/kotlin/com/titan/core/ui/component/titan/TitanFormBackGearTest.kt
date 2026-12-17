package com.titan.core.ui.component.titan

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.TitanActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The back pieces on every species form, as [TitanGearCatalogueTest] checks them on the dumbbell:
 * worn behind the body, never across the head, and never on or through what the titan holds. A
 * yoga mat fitted to a form once lay across the kettle ram's head, between its horns, and its
 * backpack's pocket showed through its kettlebell's handle.
 */
class TitanFormBackGearTest {

    @Test
    fun `on every form, the back pieces alone are drawn behind the body`() {
        val back = Gear.entries.filter { it.slot == GearSlot.BACK }.map { it.spritePart() }.toSet()
        TITAN_FORMS.forEach { art ->
            val behind = art.gearBehind.flatten().filter { it.pixels.isNotEmpty() }.map { it.part }.toSet()
            val over = (art.sprite.flatten() + art.gearFront.flatten())
                .filter { it.pixels.isNotEmpty() }
                .map { it.part }
                .toSet()
            assertEquals(art.key, back, behind)
            assertTrue("${art.key} draws ${over intersect back} over the body", (over intersect back).isEmpty())
        }
    }

    /**
     * The band hats sit in, above the skull's top across the head's columns there, is the form's
     * own ([TitanFormArt.hatBand], from the anchors [FormGear] fits the gear by). Each pose moves
     * the head and the gear by their own offsets, so the band and every back piece are placed in
     * each frame of each pose, as [TitanSprite] draws them. A back piece is drawn behind the body,
     * so what the body covers there (an ear, a horn) is not seen; any of its pixels left showing in
     * the band is on the head: a mat across the brow, between the horns, or a pack's top over it.
     */
    @Test
    fun `on every form and in every pose, no piece worn on the back shows over the head`() {
        val backParts = Gear.entries.filter { it.slot == GearSlot.BACK }.associateBy { it.spritePart() }
        val gearParts = Gear.entries.map { it.spritePart() }.toSet()
        val failures = mutableListOf<String>()
        TITAN_FORMS.forEach { art ->
            val band = art.hatBand
            frames().forEach { (activity, frame) ->
                val body = art.sprite.placed(frame).filter { it.part !in gearParts }
                val (dx, dy) = body.first { it.part == SpritePart.HEAD }.shift
                val drawn = body.flatMap { it.cells }.toSet()
                art.gearBehind.placed(frame).filter { it.part in backParts }.forEach { piece ->
                    val shown = piece.cells.distinct().filter { (x, y) ->
                        x - dx in band.columns && y - dy in band.rows && (x to y) !in drawn
                    }
                    if (shown.isNotEmpty()) {
                        failures += "${art.key} ${backParts.getValue(piece.part)} $activity at $shown"
                    }
                }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    /**
     * Worn together, a back piece and a piece held in the hands: the back piece is drawn first,
     * so the held one covers it, but not through its open middle, a kettlebell's handle, where a
     * backpack's pocket once showed and ran into it. For every form (and the dumbbell), every
     * pose and every pair, no cell the back piece is drawn on ([TitanSprite] cuts it by
     * [frontFootprint]) lies on the held piece or inside its outline.
     */
    @Test
    fun `on every form and in every pose, no piece worn on the back shows on or through a held one`() {
        val back = Gear.entries.filter { it.slot == GearSlot.BACK }
        val hands = Gear.entries.filter { it.slot == GearSlot.HANDS }
        val gearParts = Gear.entries.map { it.spritePart() }.toSet()
        val bodies = TITAN_FORMS.map { Triple(it.key, it.gearBehind, listOf(it.sprite, it.gearFront)) } +
            Triple("dumbbell", TITAN_GEAR_BEHIND, listOf(TITAN_SPRITE, TITAN_GEAR_FRONT))
        val failures = mutableListOf<String>()
        bodies.forEach { (key, behind, over) ->
            frames().forEach { (activity, frame) ->
                back.flatMap { worn -> hands.map { worn to it } }.forEach { (worn, held) ->
                    val hidden = frame.hidden + (gearParts - setOf(worn.spritePart(), held.spritePart()))
                    val shown = shownThrough(behind, over, frame, hidden, worn, held)
                    if (shown.isNotEmpty()) failures += "$key $worn over $held $activity at $shown"
                }
            }
        }
        assertTrue(failures.take(MAX_SHOWN).joinToString("\n"), failures.isEmpty())
    }

    /** The cells [worn] is drawn on, cut as [TitanSprite] cuts it, that lie on [held] or inside it. */
    @Suppress("LongParameterList")
    private fun shownThrough(
        behind: SpriteNode,
        over: List<SpriteNode>,
        frame: PoseFrame,
        hidden: Set<SpritePart>,
        worn: Gear,
        held: Gear,
    ): List<Pair<Int, Int>> {
        val cut = frontFootprint(over, frame, hidden)
        val heldAt = over.flatMap { it.placed(frame) }
            .filter { it.part == held.spritePart() }
            .flatMap { it.cells }
            .toSet()
            .let(::filledIn)
        return behind.placed(frame)
            .filter { it.part == worn.spritePart() }
            .flatMap { it.cells }
            .filter { it !in cut && it in heldAt }
            .distinct()
    }

    /**
     * [cells] and every cell inside their outline: each cell of their box the box's edge cannot
     * reach through empty cells, side by side.
     */
    private fun filledIn(cells: Set<Pair<Int, Int>>): Set<Pair<Int, Int>> {
        if (cells.isEmpty()) return cells
        val columns = cells.minOf { it.first } - 1..cells.maxOf { it.first } + 1
        val rows = cells.minOf { it.second } - 1..cells.maxOf { it.second } + 1
        val box = columns.flatMap { x -> rows.map { y -> x to y } }
        val edge = { cell: Pair<Int, Int> ->
            cell.first == columns.first ||
                cell.first == columns.last ||
                cell.second == rows.first ||
                cell.second == rows.last
        }
        var reached = box.filter(edge).toSet()
        val steps = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        while (true) {
            val next = reached + box.filter { cell ->
                cell !in cells && cell !in reached &&
                    steps.any { (dx, dy) -> (cell.first + dx to cell.second + dy) in reached }
            }
            if (next.size == reached.size) break
            reached = next
        }
        return box.filterTo(mutableSetOf()) { it !in reached }
    }

    /** Every pose, still and over its loop. */
    private fun frames(): List<Pair<TitanActivity, PoseFrame>> =
        TitanActivity.entries.flatMap { activity ->
            val moving = (0L until TitanPoses.loopMillis(activity) step FRAME_STEP).map {
                TitanPoses.frame(activity, it, still = false)
            }
            (moving + TitanPoses.frame(activity, 0, still = true)).distinct().map { activity to it }
        }

    /** A part as drawn in a frame: its pixels' cells, moved by its own offset and its parents'. */
    private class Placed(
        val part: SpritePart,
        val shift: Pair<Int, Int>,
        val cells: List<Pair<Int, Int>>,
    )

    private fun SpriteNode.placed(
        frame: PoseFrame,
        shift: Pair<Int, Int> = 0 to 0,
    ): List<Placed> {
        if (part in frame.hidden) return emptyList()
        val own = frame.offsets[part] ?: (0 to 0)
        val at = (shift.first + own.first) to (shift.second + own.second)
        val cells = pixels.flatMap { pixel ->
            (pixel.x until pixel.x + pixel.width).flatMap { x ->
                (pixel.y until pixel.y + pixel.height).map { y -> x + at.first to y + at.second }
            }
        }
        return listOf(Placed(part, at, cells)) + children.flatMap { it.placed(frame, at) }
    }

    private fun SpriteNode.flatten(): List<SpriteNode> = listOf(this) + children.flatMap { it.flatten() }

    private companion object {
        val FACE = setOf(SpritePart.BROW, SpritePart.EYE)
        const val FRAME_STEP = 40L
        const val MAX_SHOWN = 40
    }
}
