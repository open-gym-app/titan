package com.titan.feature.onboarding.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.StepProgress
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.onboarding.OnboardingStep
import com.titan.feature.onboarding.R

/** The flow's header: where you are, and the way past this question. */
@Composable
internal fun OnboardingHeader(
    step: OnboardingStep,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(HEADER_ROW_HEIGHT),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow(
                text = stringResource(
                    R.string.onboarding_step_counter,
                    step.number,
                    OnboardingStep.COUNT,
                ),
            )
            if (step.isSkippable) {
                TextButton(onClick = onSkip) {
                    Eyebrow(
                        text = stringResource(R.string.onboarding_skip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        StepProgress(step = step.number, steps = OnboardingStep.COUNT)
    }
}

/** The way on, and the way back, pinned to the bottom. */
@Composable
internal fun OnboardingFooter(
    step: OnboardingStep,
    enabled: Boolean,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.navigationBarsPadding()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth().padding(TitanTheme.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (step.previous() != null) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = enabled,
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(BACK_ICON_SIZE),
                    )
                    Spacer(modifier = Modifier.width(TitanTheme.spacing.sm))
                    Text(
                        text = stringResource(R.string.onboarding_back),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Button(
                onClick = onContinue,
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(
                        if (step.isLast) R.string.onboarding_start else R.string.onboarding_continue,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** The header row's height: the minimum interactive size. */
private val HEADER_ROW_HEIGHT: Dp = 48.dp

/** The arrow in `Back`, sized to sit on the cap height of the label beside it. */
private val BACK_ICON_SIZE: Dp = 18.dp
