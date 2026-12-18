package com.titan.core.ui.component.titan

import com.titan.core.domain.model.TitanActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A fitted sprite (`TitanSprite(fit = true)`, the roster's) is cropped to what the form draws and
 * scaled to fill its cell: checked for every form of every species, and the dumbbell.
 */
class TitanSpriteFitTest {

    private val idle = TitanPoses.frame(TitanActivity.IDLE, 0, still = true)
    private val bare = idle.hidden + GEAR_SLOT_OF_PART.keys

    @Test
    fun `every form's crop is its own pixels, well inside the stage`() {
        val crops = TITAN_FORMS.associate { it.key to crop(it.sprite) } + ("dumbbell" to crop(TITAN_SPRITE))
        crops.forEach { (key, crop) ->
            val inside = crop.left >= 0 && crop.top >= 0 && crop.right <= STAGE_W && crop.bottom <= STAGE_H
            assertTrue("$key $crop", inside)
            // The point of the crop: the stage leaves most of a cell empty.
            assertTrue("$key $crop", crop.width < STAGE_W && crop.height < STAGE_H)
        }
    }

    @Test
    fun `a fitted form fills its cell to within one step of scale, centred`() {
        TITAN_FORMS.forEach { art ->
            val crop = crop(art.sprite)
            val unit = fitScale(CELL, CELL, crop)
            val drawnW = crop.width * unit
            val drawnH = crop.height * unit
            assertTrue("${art.key} $crop", drawnW <= CELL && drawnH <= CELL)
            // One more whole step would not fit: the figure is as large as the cell allows.
            assertTrue("${art.key} $crop", crop.width * (unit + 1) > CELL || crop.height * (unit + 1) > CELL)
            assertTrue("${art.key} fills ${maxOf(drawnW, drawnH)} of $CELL", maxOf(drawnW, drawnH) >= CELL / 2)
        }
    }

    @Test
    fun `gear worn widens the crop, and hidden gear does not`() {
        val art = TITAN_FORMS.first()
        val worn = idle.hidden + (GEAR_SLOT_OF_PART.keys - SpritePart.CAPE)
        val withCape = listOfNotNull(
            visibleBounds(art.gearBehind, idle, worn),
            visibleBounds(art.sprite, idle, worn),
        ).reduce(SpriteBounds::union)

        assertTrue(withCape.width >= crop(art.sprite).width)
        assertEquals(crop(art.sprite), visibleBounds(art.sprite, idle, bare))
    }

    @Test
    fun `the scale is whole and never below one`() {
        assertEquals(1, fitScale(5f, 5f, SpriteBounds(0, 0, 20, 20)))
        assertEquals(4, fitScale(100f, 90f, SpriteBounds(3, 5, 23, 27)))
    }

    private fun crop(sprite: SpriteNode): SpriteBounds = checkNotNull(visibleBounds(sprite, idle, bare))

    private companion object {
        const val STAGE_W = 64
        const val STAGE_H = 40
        const val CELL = 192f
    }
}
