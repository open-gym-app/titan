package com.titan.core.ui.component.titan

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.BranchScores
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.PetBranch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The species forms against their source: `TitanFormPixels.kt` is generated from
 * `tools/titan-forms/forms.json`, and this is what fails when the two drift — regenerate with
 * `tools/titan-forms/forms2kt.py` rather than editing either by hand. Then the rig: what a form
 * replaces in the dumbbell's tree and how far it moves the rest.
 */
@RunWith(RobolectricTestRunner::class)
class TitanFormsTest {

    private val source: List<JsonObject> by lazy {
        Json.parseToJsonElement(File(FORMS_JSON).readText()).jsonArray.map { it.jsonObject }
    }

    // ─── The generated file is the design's ─────────────────────────────────────────────

    @Test
    fun `every form of every species has art, keyed as the store keys it`() {
        val stored = PetSpeciesCatalogue.ALL.flatMap { PetEvolution.formsOf(it) }.map { it.key }
        assertEquals(stored, TITAN_FORMS.map { it.key })
        assertEquals(stored, source.map { it.string("key") })
    }

    @Test
    fun `each form's pixels, palette and anchors are the source's`() {
        source.forEach { form ->
            val art = TITAN_FORM_ART.getValue(form.string("key"))
            val parts = form.getValue("parts").jsonObject
            FORM_PARTS.forEach { part ->
                val expected = parts[part.name]?.jsonArray.orEmpty().map { run ->
                    val cells = run.jsonArray.map { it.jsonPrimitive.content }
                    cells.dropLast(1).map(String::toInt).plus(listOf(1, inkOf(cells.last())))
                }
                val actual = art.pixels(part).map { listOf(it.x, it.y, it.width, it.height, it.ink) }
                assertEquals("${art.key} $part", expected, actual)
            }
            val palette = form.getValue("palette").jsonObject
            assertEquals(OUTLINE, palette.string("K"))
            assertEquals(art.key, "BSLDWEM".map { hex(palette.string(it.toString())) }, art.palette)
            val anchors = form.getValue("anchors").jsonObject
            assertEquals(
                art.key,
                listOf("gearDy", "faceDy", "swimLift", "shadowW").map { anchors.getValue(it).jsonPrimitive.int },
                listOf(art.gearDy, art.faceDy, art.swimLift, art.shadowWidth),
            )
        }
    }

    @Test
    fun `each form's name is the design's, in sentence case`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        source.forEach { form ->
            val art = TITAN_FORM_ART.getValue(form.string("key"))
            assertEquals(art.key, sentenceCase(form.string("name")), context.getString(art.name))
        }
    }

    // ─── The rig ────────────────────────────────────────────────────────────────────────

    @Test
    fun `a form swaps the head, its face and the legs, and keeps every other part`() {
        TITAN_FORMS.forEach { art ->
            val sprite = art.sprite
            assertEquals(art.key, partsOf(TITAN_SPRITE).toSet(), partsOf(sprite).toSet())
            FORM_PARTS.forEach { part ->
                assertEquals("${art.key} $part", rows(art.pixels(part)), rows(pixelsOf(sprite, part)))
            }
        }
    }

    @Test
    fun `the bar moves with the head's top, the food with the eyes`() {
        TITAN_FORMS.forEach { art ->
            mapOf(
                SpritePart.CORE to art.gearDy,
                SpritePart.BAR to art.gearDy,
                SpritePart.Z1 to art.gearDy,
                SpritePart.Z2 to art.gearDy,
                SpritePart.MOUTH to art.faceDy,
                SpritePart.FOOD to art.faceDy,
                SpritePart.BITE to art.faceDy,
            ).forEach { (part, dy) ->
                val moved = pixelsOf(art.sprite, part).map { it.x to it.y }
                val classic = pixelsOf(TITAN_SPRITE, part).map { it.x to it.y + dy }
                assertEquals("${art.key} $part", classic, moved)
            }
        }
    }

    @Test
    fun `the shadow is the form's width, centred, and the bite is the form's body`() {
        TITAN_FORMS.forEach { art ->
            val shadow = pixelsOf(art.sprite, SpritePart.SHADOW).single()
            assertEquals(art.shadowWidth, shadow.width)
            assertTrue(art.key, shadow.x + shadow.width / 2 == SHADOW_CENTRE)
            assertTrue(art.key, pixelsOf(art.sprite, SpritePart.BITE).all { it.ink == SpriteInk.BODY })
        }
    }

    @Test
    fun `every form stays inside the rig's bounds`() {
        TITAN_FORMS.forEach { art ->
            FORM_PARTS.flatMap(art::pixels).forEach {
                assertTrue("${art.key} x ${it.x}+${it.width}", it.x >= MIN_X && it.x + it.width - 1 <= MAX_X)
                assertTrue("${art.key} y ${it.y}", it.y in MIN_Y..MAX_Y)
            }
        }
    }

    // ─── The gear on a form ─────────────────────────────────────────────────────────────

    @Test
    fun `head gear rests on the skull, between ears and horns`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            (partsIn(GearSlot.HEAD) - SpritePart.HEADBAND).forEach { part ->
                // Its brim is on the head the face is on: every row from it down to the face is
                // drawn right across the middle, not an ear, a horn or what the titan holds up.
                val brim = gearOf(art, part).maxOf { it.y + it.height - 1 }
                expect("${art.key} $part brim at $brim", (brim..body.faceTop).all(body::acrossTheMiddle))
            }
            // The headband is across the head, clear of the eyes.
            val band = pixelsOf(art.sprite, SpritePart.HEADBAND).first { it.ink == SpriteInk.ACCENT }
            expect(
                "${art.key} headband on the eyes",
                art.pixels(SpritePart.EYE).none { band.y in it.y until it.y + it.height },
            )
            expect(
                "${art.key} headband",
                band.x > body.first(band.y) && band.x + band.width - 1 < body.last(band.y),
            )
        }
        // The hare's ears stand nine rows above its skull: the crown is not on their tips.
        val hare = TITAN_FORM_ART.getValue("rope_hare.titan.power")
        expect("hare crown", pixelsOf(hare.sprite, SpritePart.CROWN).minOf { it.y } > Body(hare).top + EAR_ROWS)
    }

    @Test
    fun `the shades cover both eyes, and everything worn on the eyes is inside the face`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            val shades = pixelsOf(art.sprite, SpritePart.SHADES)
            val top = art.pixels(SpritePart.EYE).minOf { it.y }
            art.pixels(SpritePart.EYE).filter { it.y == top }.forEach { eye ->
                (eye.x until eye.x + eye.width).forEach { x ->
                    expect("${art.key} eye at $x", shades.any { it.y == top && x in it.x until it.x + it.width })
                }
            }
            // Over the eyes, inside the face; a strap over the brow may lie on the head's outline, and
            // what hangs below the eyes (a monocle's chain) may hang free.
            val bottom = art.pixels(SpritePart.EYE).maxOf { it.y + it.height - 1 }
            val worn = partsIn(GearSlot.EYES).flatMap { part -> gearOf(art, part).map { part to it } }
            worn.filter { (_, it) -> it.y <= bottom }.forEach { (part, it) ->
                val edge = if (it.y < top) 1 else 0
                expect(
                    "${art.key} $part at ${it.x}",
                    it.x >= body.first(it.y) - edge && it.x + it.width - 1 <= body.last(it.y) + edge,
                )
            }
        }
    }

    @Test
    fun `what is worn round the neck hangs under the mouth, on the body`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            val eyes = art.pixels(SpritePart.EYE).maxOf { it.y }
            val mouth = art.pixels(SpritePart.SMILE).maxOfOrNull { it.y }?.takeIf { it < body.base - 1 }
            partsIn(GearSlot.NECK).forEach { part ->
                val worn = gearOf(art, part)
                expect("${art.key} $part under the eyes", worn.minOf { it.y } > eyes)
                // A form with a mouth wears it under the mouth, unless its mouth is at its body's tapered end.
                mouth?.let { expect("${art.key} $part under the mouth", worn.minOf { it.y } > it) }
                // Its band is across the body, no wider than it, but for the body's tapered tip; what
                // hangs from it, no wider than the band.
                val band = worn.minOf { it.y }.let { it..it + 1 }
                val (round, hanging) = worn.partition { it.y in band }
                round.filter { it.y <= body.base }.forEach {
                    expect(
                        "${art.key} $part at ${it.x}, ${it.y}",
                        it.x >= body.first(it.y) - 1 && it.x + it.width - 1 <= body.last(it.y) + 1,
                    )
                }
                val left = round.minOf { it.x }
                val right = round.maxOf { it.x + it.width - 1 }
                hanging.forEach {
                    expect(
                        "${art.key} $part hangs at ${it.x}, ${it.y}",
                        it.x >= left - 1 && it.x + it.width - 1 <= right + 1,
                    )
                }
            }
            // The band is on the body, across it; only its tail may hang below.
            pixelsOf(art.gearFront, SpritePart.SCARF).filter { it.ink == SpriteInk.ACCENT && it.width > TAIL }.forEach {
                expect("${art.key} scarf on row ${it.y}", it.y + it.height - 1 <= body.bottom)
                expect(
                    "${art.key} scarf at ${it.x}",
                    it.x > body.first(it.y) && it.x + it.width - 1 < body.last(it.y),
                )
            }
        }
    }

    @Test
    fun `the chalk is on both sides of the body, and the cape behind it`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            val chalk = pixelsOf(art.gearFront, SpritePart.CHALK).filter { it.ink == SpriteInk.W }
            val (left, right) = chalk.partition { it.x < SHADOW_CENTRE }
            expect(art.key, left.isNotEmpty() && right.isNotEmpty())
            left.forEach { expect("${art.key} chalk at ${it.x}", it.x - body.first(it.y) in 0..SIDE) }
            right.forEach { expect("${art.key} chalk at ${it.x}", body.last(it.y) - it.x in 0..SIDE) }
            // The cape is behind the body, no wider than it.
            val cloth = pixelsOf(art.gearBehind, SpritePart.CAPE).filter { it.ink == SpriteInk.ACCENT }
            expect("${art.key} cape", cloth.minOf { it.x } >= body.rows.minOf(body::first) - SIDE)
            expect("${art.key} cape", cloth.maxOf { it.x + it.width - 1 } <= body.rows.maxOf(body::last) + SIDE)
        }
    }

    @Test
    fun `what is held is at the body's sides, outside its middle`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            partsIn(GearSlot.HANDS).forEach { part ->
                val (left, right) = gearOf(art, part).partition { it.x < SHADOW_CENTRE }
                left.forEach {
                    expect("${art.key} $part at ${it.x}", it.x >= body.rows.minOf(body::first) - HELD)
                    expect("${art.key} $part at ${it.x}", it.x + it.width - 1 <= body.first(it.y) + GRIP)
                }
                right.forEach {
                    expect("${art.key} $part at ${it.x}", it.x + it.width - 1 <= body.rows.maxOf(body::last) + HELD)
                    expect("${art.key} $part at ${it.x}", it.x >= body.last(it.y) - GRIP)
                }
            }
        }
    }

    @Test
    fun `what is worn on the back hangs behind the body, from under the skull`() {
        TITAN_FORMS.forEach { art ->
            val body = Body(art)
            partsIn(GearSlot.BACK).forEach { part ->
                expect("${art.key} $part", pixelsOf(art.gearFront, part).isEmpty())
                expect("${art.key} $part", pixelsOf(art.gearBehind, part).isNotEmpty())
                val worn = gearOf(art, part)
                // Reaching past the body either side, as far as it reaches past the dumbbell's.
                expect("${art.key} $part", worn.minOf { it.x } < body.rows.minOf(body::first) + SIDE)
                expect("${art.key} $part", worn.maxOf { it.x + it.width - 1 } > body.rows.maxOf(body::last) - SIDE)
            }
        }
    }

    @Test
    fun `all of a form's gear is drawn inside the canvas`() {
        TITAN_FORMS.forEach { art ->
            val gear = GEAR.flatMap { part -> gearOf(art, part) }
            expect(art.key, gear.isNotEmpty())
            gear.forEach {
                expect(
                    "${art.key} x ${it.x}+${it.width}",
                    it.width > 0 && it.x >= 0 && it.x + it.width <= CANVAS_WIDTH,
                )
                expect(
                    "${art.key} y ${it.y}+${it.height}",
                    it.height > 0 && it.y >= 0 && it.y + it.height <= CANVAS_HEIGHT,
                )
            }
        }
    }

    @Test
    fun `a steadfast titan's mark is gold, and only its mark`() {
        val art = TITAN_FORM_ART.getValue("sled_ox.titan.engine")
        assertEquals(STEADFAST_GOLD, art.colorOf(SpriteInk.MARK, steadfast = true))
        assertEquals(hex("#4C9BE8"), art.colorOf(SpriteInk.MARK, steadfast = false))
        assertEquals(art.colorOf(SpriteInk.BODY, false), art.colorOf(SpriteInk.BODY, steadfast = true))
    }

    @Test
    fun `the lean's shares are whole percents of the scores, and none before any training`() {
        assertEquals(
            mapOf(PetBranch.POWER to 25, PetBranch.ENGINE to 65, PetBranch.FLOW to 10),
            shares(BranchScores(power = 25.0, engine = 65.0, flow = 10.0)),
        )
        assertEquals(PetBranch.entries.associateWith { 0 }, shares(BranchScores.ZERO))
    }

    /** Every gear check that failed, for every form, rather than only the first. */
    private val faults = mutableListOf<String>()

    private fun expect(
        fault: String,
        holds: Boolean,
    ) {
        if (!holds) faults += fault
    }

    @After
    fun `no gear check failed`() = assertTrue(faults.joinToString("\n"), faults.isEmpty())

    /** A form's body, read from its head's pixels and its face's: each row's first and last column. */
    private class Body(art: TitanFormArt) {
        private val cells = FACE_AND_HEAD.flatMap(
            art::pixels,
        ).flatMap { p -> (p.x until p.x + p.width).map { it to p.y } }
        private val byRow = cells.groupBy({ it.second }, { it.first })
        val rows = byRow.keys.min()..byRow.keys.max()
        val top = rows.first
        val bottom = rows.last

        /** The last row at least half as wide as the widest: where the body ends, its tip aside. */
        val base = rows.filter { width(it) * 2 >= rows.maxOf(::width) }.max()

        private fun width(y: Int) = last(y) - first(y) + 1

        val faceTop = (art.pixels(SpritePart.BROW) + art.pixels(SpritePart.EYE)).minOf { it.y }

        fun acrossTheMiddle(y: Int) = (MIDDLE_COLUMNS).all { it in byRow[y].orEmpty() }

        fun first(y: Int) = nearest(y).min()

        fun last(y: Int) = nearest(y).max()

        private fun nearest(y: Int) = byRow[y] ?: byRow.getValue(byRow.keys.minBy { kotlin.math.abs(it - y) })
    }

    private fun rows(pixels: List<SpritePixel>) = pixels.map { listOf(it.x, it.y, it.width, it.height, it.ink) }

    /** [part]'s pixels on [art], in whichever of its trees it is drawn. */
    private fun gearOf(
        art: TitanFormArt,
        part: SpritePart,
    ): List<SpritePixel> = listOf(art.sprite, art.gearFront, art.gearBehind).flatMap { pixelsOf(it, part) }

    private fun partsIn(slot: GearSlot) = GEAR_SLOT_OF_PART.filterValues { it == slot }.keys

    private fun partsOf(node: SpriteNode): List<SpritePart> = listOf(node.part) + node.children.flatMap(::partsOf)

    private fun pixelsOf(
        node: SpriteNode,
        part: SpritePart,
    ): List<SpritePixel> =
        (if (node.part == part) node.pixels else emptyList()) + node.children.flatMap { pixelsOf(it, part) }

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content

    private fun inkOf(letter: String) = if (letter == "K") SpriteInk.K else FORM_INKS["BSLDWEM".indexOf(letter)]

    private fun hex(value: String) = Color(0xFF000000 or value.removePrefix("#").toLong(HEX))

    /** The design's "Battle-Rope Hare" as the app writes it, "Battle-rope hare"; Atlas is a name. */
    private fun sentenceCase(name: String) =
        name.split(" ").mapIndexed { i, word -> if (i == 0 || word == "Atlas") word else word.lowercase() }
            .joinToString(" ")
            .let { it.first() + it.drop(1).replace(Regex("-([A-Z])")) { m -> "-" + m.groupValues[1].lowercase() } }

    private companion object {
        /** A unit test runs in its module's directory. */
        const val FORMS_JSON = "../../tools/titan-forms/forms.json"
        const val OUTLINE = "#1A1A1A"
        const val HEX = 16
        const val SHADOW_CENTRE = 32

        /** How far into a side the chalk is, or outside it the cape. */
        const val SIDE = 3

        /** How far outside its side a held thing may reach, and how far onto the body it grips: a glove's width. */
        const val HELD = 8
        const val GRIP = 7

        /** The scarf's tail, as wide as it hangs: the band is wider. */
        const val TAIL = 3
        val MIDDLE_COLUMNS = 30..33

        /** The sprite's grid. */
        const val CANVAS_WIDTH = 64
        const val CANVAS_HEIGHT = 40

        /** How far the hare's ears stand over its skull, at the least. */
        const val EAR_ROWS = 6

        // The species design's bounds, which every pose's clip and the dock's stage hold.
        const val MIN_X = 15
        const val MAX_X = 47
        const val MIN_Y = 2
        const val MAX_Y = 34
        val FACE_AND_HEAD = listOf(SpritePart.HEAD, SpritePart.BROW, SpritePart.EYE, SpritePart.SMILE)
        val GEAR = GEAR_SLOT_OF_PART.keys
        val FORM_PARTS = listOf(
            SpritePart.HEAD,
            SpritePart.BROW,
            SpritePart.EYE,
            SpritePart.SMILE,
            SpritePart.LEG_L,
            SpritePart.LEG_R,
        )
    }
}
