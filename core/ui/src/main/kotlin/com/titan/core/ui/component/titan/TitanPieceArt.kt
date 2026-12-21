package com.titan.core.ui.component.titan

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.PetForm
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.floor

/**
 * A piece of gear on its own, whole, cropped to its pixels and fitted to the box, as the inventory's
 * slot buttons, bag and sheets draw it: its layer of the sprite, or its own drawing when the layer
 * does not show it whole (see [pieceIconPixels]).
 *
 * A piece cut from the sprite is the piece as [form] wears it ([FormGear]): fitted to that body,
 * so a slot shows what the titan has on rather than the piece on another body. Null, or a form
 * this build has no art for, takes the dumbbell's fitting, as [TitanSprite] does. A piece with a
 * drawing of its own is that drawing on every form.
 *
 * With [silhouette], every pixel takes one flat grey: the shape of a piece not found yet, which
 * says what kind of thing it is and nothing of its colours. Decorative: the cell around it speaks.
 */
@Composable
fun TitanPieceArt(
    gear: Gear,
    form: PetForm?,
    modifier: Modifier = Modifier,
    silhouette: Boolean = false,
) {
    val pixels = remember(gear, form) { pieceIconPixels(gear, form) }
    val colors = TitanTheme.sprite
    val shadow = MaterialTheme.colorScheme.outline
    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        if (pixels.isEmpty()) return@Canvas
        val left = pixels.minOf { it.x }
        val top = pixels.minOf { it.y }
        val width = pixels.maxOf { it.x + it.width } - left
        val height = pixels.maxOf { it.y + it.height } - top
        // Whole device pixels per sprite pixel where they fit, so the art stays crisp.
        val fit = minOf(size.width / width, size.height / height)
        val unit = if (fit >= 1f) floor(fit) else fit
        val origin = Offset(
            x = floor((size.width - width * unit) / 2f),
            y = floor((size.height - height * unit) / 2f),
        )
        pixels.forEach { pixel ->
            drawRect(
                color = if (silhouette) shadow else colors.of(pixel.ink),
                topLeft = origin + Offset((pixel.x - left) * unit, (pixel.y - top) * unit),
                size = Size(pixel.width * unit, pixel.height * unit),
            )
        }
    }
}

/**
 * Every pixel of [gear]'s layer, wherever the sprite or the hand-drawn gear holds it, fitted to
 * [form]'s body; the dumbbell's for none, or a form this build has no art for.
 */
internal fun piecePixels(
    gear: Gear,
    form: PetForm? = null,
): List<SpritePixel> = piecePixels(gear, form?.let { TITAN_FORM_ART[it.key] })

/** Every pixel of [gear]'s layer fitted to [art]'s body, or the dumbbell's for none. */
internal fun piecePixels(
    gear: Gear,
    art: TitanFormArt?,
): List<SpritePixel> {
    val part = gear.spritePart()
    val layers = if (art == null) {
        listOf(TITAN_GEAR_BEHIND, TITAN_SPRITE, TITAN_GEAR_FRONT)
    } else {
        listOf(art.gearBehind, art.sprite, art.gearFront)
    }
    return layers.flatMap { it.pixelsOf(part) }
}

private fun SpriteNode.pixelsOf(part: SpritePart): List<SpritePixel> =
    if (this.part == part) {
        pixels + children.flatMap { it.allPixels() }
    } else {
        children.flatMap { it.pixelsOf(part) }
    }

private fun SpriteNode.allPixels(): List<SpritePixel> = pixels + children.flatMap { it.allPixels() }
