package com.titan.core.domain.model

/**
 * What a pet is at one point of its evolution: its species, its stage and, from [PetStage.ADULT] on, its [PetBranch].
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
     * `species.stage[.branch]`, lower case — `iron_cub.hatchling`, `atlas.titan.flow`: what the form's name and drawing
     * are found under.
     */
    val key: String
        get() = listOfNotNull(speciesId, stage.name.lowercase(), branch?.key).joinToString(".")
}
