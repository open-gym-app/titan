package com.titan.core.ui.component.titan

import com.titan.core.domain.model.GearSlot

/** A cell of the sprite's grid: its column, then its row. */
internal typealias GridCell = Pair<Int, Int>

/**
 * The cells the gear worn in front covers in [frame], each piece's enclosed holes closed: where
 * nothing worn on the back is drawn.
 *
 * A back piece is drawn before the body and the front gear, so the front gear always covers it;
 * but through a piece's open middle (a kettlebell's handle, a ring) the back piece would show,
 * its colours and outline running into what the titan holds. Which pieces meet depends on what
 * is worn together, so the cut is made here, as the sprite is drawn, rather than in the fit of
 * either piece ([FormGear]), which would leave a pack's pocket notched with nothing in its hand.
 *
 * @param layers the trees the front gear is drawn in: the sprite (the headband, shades and crown)
 *   and the front gear layer.
 * @param hidden the parts not drawn: the pose's, and the gear not worn.
 */
internal fun frontFootprint(
    layers: List<SpriteNode>,
    frame: PoseFrame,
    hidden: Set<SpritePart>,
): Set<GridCell> =
    layers
        .flatMap { it.frontPieces(frame, hidden, 0 to 0) }
        .flatMapTo(mutableSetOf()) { closed(it) }

/** Each worn front piece under this node, as the cells it is drawn on in [frame]. */
private fun SpriteNode.frontPieces(
    frame: PoseFrame,
    hidden: Set<SpritePart>,
    shift: Pair<Int, Int>,
): List<Set<GridCell>> {
    if (part in hidden) return emptyList()
    val own = frame.offsets[part] ?: (0 to 0)
    val at = (shift.first + own.first) to (shift.second + own.second)
    val slot = GEAR_SLOT_OF_PART[part]
    return if (slot != null && slot != GearSlot.BACK) {
        listOf(cellsOf(frame, hidden, at))
    } else {
        children.flatMap { it.frontPieces(frame, hidden, at) }
    }
}

/** This node's cells and its children's, in [frame]. */
private fun SpriteNode.cellsOf(
    frame: PoseFrame,
    hidden: Set<SpritePart>,
    at: Pair<Int, Int>,
): Set<GridCell> {
    val own = pixels.flatMap { pixel ->
        (pixel.x until pixel.x + pixel.width).flatMap { x ->
            (pixel.y until pixel.y + pixel.height).map { y -> x + at.first to y + at.second }
        }
    }
    val below = children.filter { it.part !in hidden }.flatMap { child ->
        val offset = frame.offsets[child.part] ?: (0 to 0)
        child.cellsOf(frame, hidden, (at.first + offset.first) to (at.second + offset.second))
    }
    return (own + below).toSet()
}

/**
 * [cells] with the holes they enclose filled in: every cell of their box that the outside cannot
 * reach stepping up, down, left or right between them. A diagonal step of the outline closes it.
 */
internal fun closed(cells: Set<GridCell>): Set<GridCell> {
    if (cells.isEmpty()) return cells
    val left = cells.minOf { it.first } - 1
    val right = cells.maxOf { it.first } + 1
    val top = cells.minOf { it.second } - 1
    val bottom = cells.maxOf { it.second } + 1
    val outside = mutableSetOf(left to top)
    val queue = ArrayDeque(outside)
    while (queue.isNotEmpty()) {
        val (x, y) = queue.removeFirst()
        listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).forEach { next ->
            val inBox = next.first in left..right && next.second in top..bottom
            if (inBox && next !in cells && outside.add(next)) queue.addLast(next)
        }
    }
    return (left..right).flatMap { x -> (top..bottom).map { y -> x to y } }.filterTo(mutableSetOf()) { it !in outside }
}
