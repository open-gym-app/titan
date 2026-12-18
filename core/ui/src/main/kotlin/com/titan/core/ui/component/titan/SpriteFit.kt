package com.titan.core.ui.component.titan

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.floor

/*
 * Where the sprite's grid lands in the space it is given: on the stage, the whole 64 x 40 grid
 * centred on the bottom; fitted (a roster cell), the pixels the pose draws, cropped, scaled up and
 * centred both ways. Whole device pixels per sprite pixel either way.
 */

/**
 * The device pixels per sprite pixel and the grid's top-left corner in [size]: the whole
 * [gridWidth] x [gridHeight] stage's when [crop] is null, else [crop] fitted and centred.
 */
internal fun placement(
    size: Size,
    crop: SpriteBounds?,
    gridWidth: Int,
    gridHeight: Int,
): Pair<Float, Offset> {
    if (crop == null) {
        val unit = pixelScale(size.width, size.height).toFloat()
        return unit to Offset(
            x = ((size.width - gridWidth * unit) / 2f).toInt().toFloat(),
            y = (size.height - gridHeight * unit).toInt().toFloat(),
        )
    }
    val unit = fitScale(size.width, size.height, crop).toFloat()
    return unit to Offset(
        x = floor((size.width - crop.width * unit) / 2f - crop.left * unit),
        y = floor((size.height - crop.height * unit) / 2f - crop.top * unit),
    )
}

/** The largest whole number of device pixels per sprite pixel that fits [crop] in [width] by [height]. */
internal fun fitScale(
    width: Float,
    height: Float,
    crop: SpriteBounds,
): Int = minOf(width / crop.width, height / crop.height).toInt().coerceAtLeast(1)

/** A box of sprite cells, right and bottom exclusive. */
internal data class SpriteBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    fun union(other: SpriteBounds) =
        SpriteBounds(
            left = minOf(left, other.left),
            top = minOf(top, other.top),
            right = maxOf(right, other.right),
            bottom = maxOf(bottom, other.bottom),
        )
}

/**
 * The cells [node] and its children cover in [frame], as [drawNode] places them, or null when it
 * draws nothing: what a fitted sprite is cropped to. A cut around what is held is not taken out,
 * so the box can only be as large as the pixels drawn, never smaller.
 */
internal fun visibleBounds(
    node: SpriteNode,
    frame: PoseFrame,
    hidden: Set<SpritePart>,
    shift: Pair<Int, Int> = 0 to 0,
    alpha: Float = 1f,
): SpriteBounds? {
    if (node.part in hidden) return null
    val own = frame.offsets[node.part] ?: (0 to 0)
    val at = (shift.first + own.first) to (shift.second + own.second)
    val opacity = alpha * node.alpha * (frame.alphas[node.part] ?: 1f)
    if (opacity <= 0f) return null
    val pixels = node.pixels.map {
        SpriteBounds(it.x + at.first, it.y + at.second, it.x + at.first + it.width, it.y + at.second + it.height)
    }
    val children = node.children.mapNotNull { visibleBounds(it, frame, hidden, at, opacity) }
    return (pixels + children).reduceOrNull(SpriteBounds::union)
}
