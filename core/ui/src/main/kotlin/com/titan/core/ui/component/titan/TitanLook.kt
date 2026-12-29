package com.titan.core.ui.component.titan

import androidx.compose.runtime.Immutable
import androidx.compose.ui.semantics.SemanticsPropertyKey
import com.titan.core.domain.model.PetForm

/**
 * How one titan looks: what [TitanSprite] draws, and the only way to tell it.
 *
 * @property form the species form, at its stage and branch.
 * @property gear the keys of the gear worn, one per body slot.
 * @property steadfast whether the form's branch mark wears the steadfast trim.
 */
@Immutable
data class TitanLook(
    val form: PetForm?,
    val gear: List<String>,
    val steadfast: Boolean,
)

/**
 * The look a [TitanSprite] was drawn with, on its node: a test reads it to check that a screen draws its titan, species
 * and gear.
 */
val TitanLookKey = SemanticsPropertyKey<TitanLook>("TitanLook")
