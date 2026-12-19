package com.titan.core.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.R

/**
 * `SS A1` — which superset an exercise is in, and where it sits inside it.
 *
 * @param label the marker for this exercise — `A1`, `A2`, `B1` — from [supersetLabels].
 */
@Composable
fun SupersetBadge(
    label: String,
    modifier: Modifier = Modifier,
) {
    TitanBadge(
        text = stringResource(R.string.superset_badge, label),
        tone = BadgeTone.ACCENT,
        modifier = modifier,
    )
}
