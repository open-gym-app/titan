package com.titan.feature.titan.roster

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.ui.theme.TitanTheme

// Previews

/** Three titans: the active one in its gear, one paused with a full tank, one paused hungry. */
internal val PREVIEW_ROSTER = listOf(
    RosterTitan(
        petId = 1,
        speciesId = "iron_cub",
        name = "Brick",
        level = 14,
        stage = PetStage.JUVENILE,
        branch = null,
        fuel = 62,
        active = true,
        worn = listOf(Gear.HEADBAND.key, Gear.CAPE.key),
        form = PetForm("iron_cub", PetStage.JUVENILE, null),
    ),
    RosterTitan(
        petId = 2,
        speciesId = "box_frog",
        name = null,
        level = 31,
        stage = PetStage.ADULT,
        branch = PetBranch.FLOW,
        fuel = 18,
        active = false,
        worn = listOf(Gear.MONOCLE.key),
        form = PetForm("box_frog", PetStage.ADULT, PetBranch.FLOW),
    ),
    RosterTitan(
        petId = 3,
        speciesId = "atlas",
        name = null,
        level = 1,
        stage = PetStage.HATCHLING,
        branch = null,
        fuel = 80,
        active = false,
        form = PetForm("atlas", PetStage.HATCHLING, null),
    ),
)

@Preview(name = "Titan roster", widthDp = 390, heightDp = 700)
@Preview(name = "Titan roster, dark", widthDp = 390, heightDp = 700, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun RosterPreview() {
    TitanTheme(reducedMotion = true) {
        RosterScreen(RosterUiState.Ready(PREVIEW_ROSTER), {}, {})
    }
}

@Preview(name = "Titan roster, one titan", widthDp = 390, heightDp = 400)
@Composable
fun RosterOnePreview() {
    TitanTheme(reducedMotion = true) {
        RosterScreen(RosterUiState.Ready(PREVIEW_ROSTER.take(1)), {}, {})
    }
}

@Preview(name = "Titan roster, none", widthDp = 390, heightDp = 400, uiMode = UI_MODE_NIGHT_YES)
@Composable
fun RosterEmptyPreview() {
    TitanTheme(reducedMotion = true) {
        RosterScreen(RosterUiState.Ready(emptyList()), {}, {})
    }
}

@Preview(name = "Titan roster, a release to confirm", widthDp = 390, heightDp = 700)
@Composable
fun RosterReleasePreview() {
    TitanTheme(reducedMotion = true) {
        RosterScreen(RosterUiState.Ready(PREVIEW_ROSTER, releasing = PREVIEW_ROSTER[2]), {}, {})
    }
}
