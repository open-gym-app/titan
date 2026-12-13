package com.titan.core.ui.component.titan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetSpeciesCatalogue
import com.titan.core.domain.model.BranchScores
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.PetSpecies
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.R
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.theme.TitanTheme
import kotlin.math.roundToInt

/*
 * How a titan's training shapes it: the lean before it branches, and the forms it takes.
 */

// ─── Lean ───────────────────────────────────────────────────────────────────────────────

/**
 * Which way a titan that has not branched yet is leaning: "Leaning Engine", then each branch's
 * share of the scores as a bar in its mark colour. Shown from level 20, so the branch at 25 is
 * never a surprise the user could not have steered.
 *
 * One node to a screen reader, saying the lean and the three shares.
 */
@Composable
fun TitanLean(
    lean: PetLean,
    modifier: Modifier = Modifier,
) {
    val shares = shares(lean.scores)
    val heading = stringResource(R.string.titan_lean_heading, lean.toward.label())
    val labels = PetBranch.entries.map { it.label() }
    val spoken = stringResource(
        R.string.titan_lean_description,
        heading,
        labels[0],
        shares.getValue(PetBranch.POWER),
        labels[1],
        shares.getValue(PetBranch.ENGINE),
        labels[2],
        shares.getValue(PetBranch.FLOW),
    )
    Column(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Text(heading, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.titan_lean_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PetBranch.entries.forEachIndexed { index, branch ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                Text(labels[index], style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(LEAN_LABEL))
                LinearProgressIndicator(
                    progress = { shares.getValue(branch) / PERCENT.toFloat() },
                    modifier = Modifier.weight(1f).height(6.dp),
                    color = BRANCH_MARK.getValue(branch),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(
                    stringResource(R.string.titan_lean_share, shares.getValue(branch)),
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Each branch's whole-percent share of [scores]; all nought before any training counts. */
internal fun shares(scores: BranchScores): Map<PetBranch, Int> =
    PetBranch.entries.associateWith { branch ->
        if (scores.sum > 0.0) (scores[branch] / scores.sum * PERCENT).roundToInt() else 0
    }

/** The branch marks, as the species design draws them: the same hue on every species. */
private val BRANCH_MARK = mapOf(
    PetBranch.POWER to Color(0xFFE0533D),
    PetBranch.ENGINE to Color(0xFF4C9BE8),
    PetBranch.FLOW to Color(0xFF3FBF8F),
)

private const val PERCENT = 100
private val LEAN_LABEL = 72.dp

// ─── Previews ───────────────────────────────────────────────────────────────────────────

/** Every species, each in its eight forms: hatchling, juvenile, then adult and titan per branch. */
@Preview(name = "Titan forms, every species", widthDp = 400, heightDp = 540)
@Composable
fun TitanFormsPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) { FormCatalogue(PetSpeciesCatalogue.ALL) }
}

@Preview(name = "Titan forms, every species, dark", widthDp = 400, heightDp = 540)
@Composable
fun TitanFormsDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) { FormCatalogue(PetSpeciesCatalogue.ALL) }
}

/** One branch's titan in every pose, steadfast, beside its ghost: the rig's anchors at work. */
@Preview(name = "Titan form, every pose", widthDp = 360, heightDp = 640)
@Composable
fun TitanFormPosesPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        PoseCatalogue(PetForm("sled_ox", PetStage.TITAN, PetBranch.ENGINE))
    }
}

/** The smallest form in every pose: the hatchling the gear and the pool have to fit. */
@Preview(name = "Titan hatchling, every pose", widthDp = 360, heightDp = 640)
@Composable
fun TitanHatchlingPosesPreview() {
    TitanTheme(theme = ThemePreference.DARK, reducedMotion = true) {
        PoseCatalogue(PetForm("chalk_sprite", PetStage.HATCHLING, null))
    }
}

/**
 * Every species small, grown and fully grown, each in a set of gear: every slot fitted to bodies
 * of every size and shape.
 */
@Preview(name = "Titan lean", widthDp = 360)
@Composable
fun TitanLeanPreview() {
    TitanTheme(theme = ThemePreference.LIGHT, reducedMotion = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            TitanCard(modifier = Modifier.padding(TitanTheme.spacing.md)) {
                TitanLean(
                    PetLean(BranchScores(power = 120.0, engine = 310.0, flow = 45.0), PetBranch.ENGINE),
                    modifier = Modifier.padding(TitanTheme.spacing.card),
                )
            }
        }
    }
}

@Composable
private fun FormCatalogue(species: List<PetSpecies>) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.padding(TitanTheme.spacing.sm)) {
            species.forEach { one ->
                Row {
                    PetEvolution.formsOf(one).forEach { form ->
                        TitanSprite(
                            activity = TitanActivity.IDLE,
                            gear = emptyList(),
                            form = form,
                            contentDescription = form.key,
                            bare = true,
                            modifier = Modifier.weight(1f).height(FORM_HEIGHT.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PoseCatalogue(form: PetForm) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            TitanActivity.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                    pair.forEach { activity ->
                        TitanSprite(
                            activity = activity,
                            gear = PREVIEW_GEAR.getValue(activity),
                            form = form,
                            steadfast = true,
                            contentDescription = activity.key,
                            modifier = Modifier.weight(1f).height(POSE_HEIGHT.dp),
                        )
                    }
                }
            }
            TitanSprite(
                activity = TitanActivity.IDLE,
                gear = listOf("crown"),
                form = form,
                ghost = true,
                contentDescription = "ghost",
                modifier = Modifier.fillMaxWidth().height(POSE_HEIGHT.dp),
            )
        }
    }
}

private const val FORM_HEIGHT = 40

private const val POSE_HEIGHT = 120
