package com.titan.core.domain.model

/**
 * How grown a pet is.
 *
 * @property fromLevel the first level at which a pet is at this stage.
 */
enum class PetStage(val fromLevel: Int) {

    /** Fresh out of the egg. */
    HATCHLING(fromLevel = 1),

    /** Past its first weeks of training. */
    JUVENILE(fromLevel = 10),

    /** Fully grown. */
    ADULT(fromLevel = 25),

    /** The last stage, and the product's own word for the companion. */
    TITAN(fromLevel = 50),
}
