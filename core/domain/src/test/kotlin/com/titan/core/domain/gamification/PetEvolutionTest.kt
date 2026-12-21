package com.titan.core.domain.gamification

import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PetEvolutionTest {

    @Test
    fun `every species has eight forms, keyed species dot stage dot branch`() {
        val forms = PetEvolution.formsOf(PetSpeciesCatalogue.KETTLE_RAM)

        assertEquals(
            listOf(
                "kettle_ram.hatchling",
                "kettle_ram.juvenile",
                "kettle_ram.adult.power",
                "kettle_ram.adult.engine",
                "kettle_ram.adult.flow",
                "kettle_ram.titan.power",
                "kettle_ram.titan.engine",
                "kettle_ram.titan.flow",
            ),
            forms.map(PetForm::key),
        )
        assertEquals(96, PetSpeciesCatalogue.ALL.flatMap(PetEvolution::formsOf).map(PetForm::key).toSet().size)
    }

    @Test
    fun `the branch keys are what a pet row stores`() {
        // Pinned: a key is written to the pet table and ends every adult and titan form key.
        assertEquals(listOf("power", "engine", "flow"), PetBranch.entries.map(PetBranch::key))
        assertEquals(PetBranch.FLOW, PetBranch.fromKey("flow"))
        assertNull(PetBranch.fromKey("aerial"))
        assertNull(PetBranch.fromKey(null))
    }

    @Test
    fun `a form has a branch from the adult stage on, and only then`() {
        assertThrows(IllegalArgumentException::class.java) { PetForm("atlas", PetStage.JUVENILE, PetBranch.FLOW) }
        assertThrows(IllegalArgumentException::class.java) { PetForm("atlas", PetStage.ADULT, branch = null) }
    }

    @Test
    fun `a pet's form is its stage's, and from the adult stage its stored branch's`() {
        assertEquals("atlas.hatchling", PetEvolution.formOf(pet(PetStage.HATCHLING))?.key)
        assertEquals("atlas.juvenile", PetEvolution.formOf(pet(PetStage.JUVENILE, PetBranch.POWER))?.key)
        assertEquals("atlas.adult.flow", PetEvolution.formOf(pet(PetStage.ADULT, PetBranch.FLOW))?.key)
        assertEquals("atlas.titan.engine", PetEvolution.formOf(pet(PetStage.TITAN, PetBranch.ENGINE))?.key)
    }

    @Test
    fun `a grown pet with no branch yet reads as its juvenile form, until it is settled`() {
        val grown = pet(PetStage.TITAN)

        assertEquals("atlas.juvenile", PetEvolution.formOf(grown)?.key)
        assertTrue(PetEvolution.isUnsettled(grown))
        assertFalse(PetEvolution.isUnsettled(pet(PetStage.JUVENILE)))
        assertFalse(PetEvolution.isUnsettled(pet(PetStage.ADULT, PetBranch.POWER)))
    }

    @Test
    fun `an evolution is revealed until the user has seen that form`() {
        assertNull(PetEvolution.revealOf(pet(PetStage.HATCHLING)))
        assertEquals("atlas.juvenile", PetEvolution.revealOf(pet(PetStage.JUVENILE))?.key)
        assertNull(PetEvolution.revealOf(pet(PetStage.JUVENILE).copy(formSeen = "atlas.juvenile")))
        assertEquals(
            "atlas.titan.power",
            PetEvolution.revealOf(pet(PetStage.TITAN, PetBranch.POWER).copy(formSeen = "atlas.juvenile"))?.key,
        )
        // A grown pet waiting for its branch has nothing new to show yet.
        assertNull(PetEvolution.revealOf(pet(PetStage.TITAN).copy(formSeen = "atlas.juvenile")))
        assertNull(PetEvolution.revealOf(pet(PetStage.TITAN, PetBranch.POWER).copy(speciesId = "from_the_future")))
    }

    @Test
    fun `an evolution is from the form the user last saw, the hatchling when none is recorded`() {
        val titan = pet(PetStage.TITAN, PetBranch.POWER)
        assertEquals("atlas.hatchling", PetEvolution.lastSeenOf(titan)?.key)
        assertEquals("atlas.juvenile", PetEvolution.lastSeenOf(titan.copy(formSeen = "atlas.juvenile"))?.key)
        assertNull(PetEvolution.lastSeenOf(titan.copy(formSeen = "atlas.elder")))
        assertNull(PetEvolution.lastSeenOf(titan.copy(speciesId = "from_the_future")))
    }

    @Test
    fun `a species this build does not know has no form`() {
        assertNull(PetEvolution.formOf(pet(PetStage.ADULT, PetBranch.POWER).copy(speciesId = "from_the_future")))
    }

    @Test
    fun `a pet leans from level twenty until it branches`() {
        fun at(
            level: Int,
            branch: PetBranch? = null,
        ) = pet(PetStage.HATCHLING, branch).copy(xp = XpCalculator.xpRequiredForLevel(level))

        assertFalse(PetEvolution.isLeaning(at(PetBranchRules.LEAN_FROM_LEVEL - 1)))
        assertTrue(PetEvolution.isLeaning(at(PetBranchRules.LEAN_FROM_LEVEL)))
        assertTrue(PetEvolution.isLeaning(at(PetStage.ADULT.fromLevel - 1)))
        assertFalse(PetEvolution.isLeaning(at(PetStage.ADULT.fromLevel)))
        assertFalse(PetEvolution.isLeaning(at(PetBranchRules.LEAN_FROM_LEVEL, PetBranch.POWER)))
    }

    private fun pet(
        stage: PetStage,
        branch: PetBranch? = null,
    ) = Pet(
        id = 1,
        speciesId = PetSpeciesCatalogue.ATLAS.id,
        hatchedAt = Instant.EPOCH,
        xp = XpCalculator.xpRequiredForLevel(stage.fromLevel),
        stats = PetStats.ZERO,
        nickname = null,
        isActive = true,
        branch = branch,
    )
}
