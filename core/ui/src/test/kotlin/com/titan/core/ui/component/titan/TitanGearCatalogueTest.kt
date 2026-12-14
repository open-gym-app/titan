package com.titan.core.ui.component.titan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Every piece of the catalogue can be drawn, shown and named, in every slot and every language. */
@RunWith(RobolectricTestRunner::class)
class TitanGearCatalogueTest {

    @Test
    fun `every piece is drawn on a layer of its own that has pixels`() {
        val drawn = listOf(TITAN_SPRITE, TITAN_GEAR_BEHIND, TITAN_GEAR_FRONT)
            .flatMap { it.flatten() }
            .filter { it.pixels.isNotEmpty() }
            .groupBy { it.part }

        val parts = Gear.entries.map { it.spritePart() }
        assertEquals(parts.size, parts.toSet().size)
        Gear.entries.forEach { piece ->
            assertTrue("$piece has no pixels", drawn[piece.spritePart()].orEmpty().isNotEmpty())
        }
    }

    @Test
    fun `every piece stays on the sprite's grid`() {
        listOf(TITAN_GEAR_BEHIND, TITAN_GEAR_FRONT).flatMap { it.flatten() }.flatMap { it.pixels }.forEach { pixel ->
            assertTrue(pixel.x >= 0 && pixel.y >= 0 && pixel.width > 0 && pixel.height > 0)
            assertTrue(pixel.x + pixel.width <= GRID_WIDTH && pixel.y + pixel.height <= GRID_HEIGHT)
        }
    }

    @Test
    fun `each layer knows the slot it is worn in`() {
        Gear.entries.forEach { assertEquals(it.slot, GEAR_SLOT_OF_PART.getValue(it.spritePart())) }
        assertEquals(GearSlot.entries.toSet(), GEAR_SLOT_OF_PART.values.toSet())
    }

    @Test
    fun `every piece has an icon`() {
        Gear.entries.forEach { TitanIcons.of(it) }
        assertEquals(Gear.entries.size, Gear.entries.map { TitanIcons.of(it) }.toSet().size)
    }

    @Test
    fun `every piece has a name and a description in every language, no two names alike in a slot`() {
        LOCALES.forEach { locale ->
            RuntimeEnvironment.setQualifiers(locale)
            val context = ApplicationProvider.getApplicationContext<Context>()
            fun text(name: String): String {
                val id = runCatching { R.string::class.java.getField(name).getInt(null) }.getOrDefault(0)
                assertNotEquals("$locale: $name is missing", 0, id)
                return context.getString(id)
            }

            Gear.entries.groupBy { it.slot }.forEach { (slot, pieces) ->
                val names = pieces.map { text("titan_gear_${it.key}") }
                assertEquals("$locale $slot: $names", names.size, names.toSet().size)
                pieces.forEach { piece ->
                    val description = text("titan_gear_${piece.key}_description")
                    assertTrue("$locale ${piece.key}", description.isNotBlank())
                }
            }
        }
    }

    private fun SpriteNode.flatten(): List<SpriteNode> = listOf(this) + children.flatMap { it.flatten() }

    private companion object {
        val LOCALES = listOf("en", "es", "fr", "pt-rBR")
        const val GRID_WIDTH = 64
        const val GRID_HEIGHT = 40
    }
}
