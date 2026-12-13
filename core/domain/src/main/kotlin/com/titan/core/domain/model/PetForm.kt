package com.titan.core.domain.model

/**
 * What a pet is at one point of its evolution: its species, its stage and, from
 * [PetStage.ADULT] on, its [PetBranch]. Each species has eight — a hatchling, a juvenile, and
 * three branches at each of the last two stages — and each has a name and a drawing of its own.
 *
 * Nothing stores a form: a pet row holds its species, its XP and its branch, and
 * [com.titan.core.domain.gamification.PetEvolution.formOf] reads the form off them.
 *
 * @property speciesId the species' stable id.
 * @property stage how grown it is.
 * @property branch which way it grew, from [PetStage.ADULT] on; null before.
 */
data class PetForm(
    val speciesId: String,
    val stage: PetStage,
    val branch: PetBranch?,
) {

    init {
        require(
            (branch != null) == (stage >= PetStage.ADULT),
        ) { "a form has a branch from the adult stage on, and only then" }
    }

    /**
     * `species.stage[.branch]`, lower case — `iron_cub.hatchling`, `atlas.titan.flow`: what the
     * form's name and drawing are found under. **A storage contract** in the sense that names and
     * drawings in every locale and the generated sprite table are keyed by it.
     */
    val key: String
        get() = listOfNotNull(speciesId, stage.name.lowercase(), branch?.key).joinToString(".")
}
