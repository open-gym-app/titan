package com.titan.feature.progression.achievements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.achievements.component.LatestMedalCard
import com.titan.feature.progression.achievements.component.MedalShelf
import com.titan.feature.progression.achievements.component.NoMedalsYetCard

@Composable
fun AchievementsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AchievementsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    AchievementsScreen(state = state, onBack = onBack, modifier = modifier)
}

/** Every milestone in the catalogue as a medal, with the newest one struck again on the way in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AchievementsScreen(
    state: AchievementsUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.achievements_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.progression_detail_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (state.isLoading) return@Scaffold

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = TitanTheme.spacing.screen,
                    vertical = TitanTheme.spacing.md,
                ),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            SectionHeading(
                text = stringResource(R.string.achievements_heading),
                trailing = {
                    Text(
                        text = stringResource(
                            R.string.achievements_count,
                            state.unlockedCount,
                            state.entries.size,
                        ),
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )

            Text(
                text = stringResource(R.string.achievements_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )

            val latest = state.latest
            if (latest == null) {
                NoMedalsYetCard()
            } else {
                key(latest.achievement.id) { LatestMedalCard(entry = latest) }
            }

            MedalShelf(entries = state.entries)
        }
    }
}

// Previews

@Preview(name = "Achievements", showBackground = true, heightDp = 760)
@Composable
fun AchievementsScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        AchievementsScreen(state = populatedAchievements(), onBack = {})
    }
}

/** Every label at twice its size. */
@Preview(name = "Achievements - twice the font", showBackground = true, heightDp = 1400, fontScale = 2f)
@Composable
fun AchievementsScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        AchievementsScreen(state = populatedAchievements(), onBack = {})
    }
}

@Preview(name = "Achievements - dark", showBackground = true, heightDp = 760)
@Composable
fun AchievementsScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        AchievementsScreen(state = populatedAchievements(), onBack = {})
    }
}

@Preview(name = "Achievements - none held", showBackground = true, heightDp = 760)
@Composable
fun AchievementsScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        AchievementsScreen(state = emptyAchievements(), onBack = {})
    }
}
