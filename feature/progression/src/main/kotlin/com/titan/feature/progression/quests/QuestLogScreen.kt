package com.titan.feature.progression.quests

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EmojiEvents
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.IconTile
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanTabRow
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.quests.component.ClearedQuestRow
import com.titan.feature.progression.quests.component.LevelHeroCard
import com.titan.feature.progression.quests.component.QuestPeriodHeader
import com.titan.feature.progression.quests.component.QuestRow
import com.titan.feature.progression.quests.component.RecentLootCard
import com.titan.feature.progression.quests.component.StreakCard
import kotlinx.coroutines.launch

@Composable
fun QuestLogRoute(
    onBack: () -> Unit,
    onOpenAchievements: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: QuestLogViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    QuestLogScreen(
        state = state,
        onBack = onBack,
        onOpenAchievements = onOpenAchievements,
        modifier = modifier,
    )
}

/** The quest board: level and rank, streak, and what there is to clear this week and this month. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuestLogScreen(
    state: QuestLogUiState,
    onBack: () -> Unit,
    onOpenAchievements: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(left = 0, top = 0, right = 0, bottom = 0),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.quest_log_title)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = TitanTheme.spacing.screen,
                    vertical = TitanTheme.spacing.md,
                ),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xl),
        ) {
            LevelHeroCard(progress = state.progress, title = state.levelTitle)

            StreakCard(
                progress = state.progress,
                isLive = state.isStreakLive,
                isOnBest = state.isOnBestStreak,
                protection = state.protection,
                sessionsThisWeek = state.sessionsThisWeek,
                isWeekGoalMet = state.isWeekGoalMet,
                weeklyGoal = state.weeklyGoal,
            )

            QuestSections(state = state)

            AchievementsLink(
                unlocked = state.achievementsUnlocked,
                total = state.achievementsTotal,
                onClick = onOpenAchievements,
            )

            if (state.showsLoot) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
                ) {
                    SectionHeading(text = stringResource(R.string.quest_log_loot_heading))
                    RecentLootCard(drops = state.recentLoot)
                }
            }
        }
    }
}

/** The board, one tab per cadence, swipeable. */
@Composable
private fun QuestSections(
    state: QuestLogUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        SectionHeading(text = stringResource(R.string.quest_log_quests_heading))

        if (state.showsEmptyQuests) {
            Text(
                text = stringResource(R.string.quest_log_quests_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        val boards = state.boards
        if (boards.isEmpty()) return@Column

        val pager = rememberPagerState { boards.size }
        val scope = rememberCoroutineScope()

        TitanTabRow(
            labels = boards.map { it.period.heading() },
            selectedIndex = pager.currentPage,
            onSelect = { page -> scope.launch { pager.animateScrollToPage(page) } },
        )

        HorizontalPager(
            state = pager,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
        ) { page ->
            QuestGroup(board = boards[page])
        }
    }
}

/** One cadence: its score, the quests still open, and the ones already banked underneath. */
@Composable
private fun QuestGroup(
    board: QuestPeriodBoard,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        QuestPeriodHeader(board = board)

        board.live.forEachIndexed { index, row ->
            QuestRow(row = row)
            if (index != board.live.lastIndex) {
                HairlineDivider()
            }
        }

        if (board.cleared.isNotEmpty()) {
            Text(
                text = stringResource(R.string.quest_log_quests_cleared, board.cleared.size),
                style = TitanTheme.typography.eyebrow,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = TitanTheme.spacing.sm),
            )
            board.cleared.forEach { row -> ClearedQuestRow(row = row) }
        }
    }
}

/** The way to the achievements, as one row saying how many are held. */
@Composable
private fun AchievementsLink(
    unlocked: Int,
    total: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = stringResource(R.string.quest_log_achievements_count, unlocked, total)
    val spoken = stringResource(R.string.quest_log_achievements_link_description, unlocked, total)

    TitanCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.card),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon = Icons.Outlined.EmojiEvents)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.quest_log_achievements_heading),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.quest_log_achievements_link_caption),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = count,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Previews

@Preview(name = "Quest log", showBackground = true, heightDp = 1400)
@Composable
fun QuestLogScreenPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        QuestLogScreen(state = populatedQuestLog(), onBack = {}, onOpenAchievements = {})
    }
}

/** Every label at twice its size. */
@Preview(name = "Quest log - twice the font", showBackground = true, heightDp = 2400, fontScale = 2f)
@Composable
fun QuestLogScreenLargeFontPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        QuestLogScreen(state = populatedQuestLog(), onBack = {}, onOpenAchievements = {})
    }
}

@Preview(name = "Quest log - dark", showBackground = true, heightDp = 1400)
@Composable
fun QuestLogScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        QuestLogScreen(state = populatedQuestLog(), onBack = {}, onOpenAchievements = {})
    }
}

@Preview(name = "Quest log - brand new", showBackground = true, heightDp = 1400)
@Composable
fun QuestLogScreenEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        QuestLogScreen(state = emptyQuestLog(), onBack = {}, onOpenAchievements = {})
    }
}

@Preview(name = "Quest log - just levelled up", showBackground = true, heightDp = 1400)
@Composable
fun QuestLogScreenLevelledUpPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        QuestLogScreen(state = justLevelledUpQuestLog(), onBack = {}, onOpenAchievements = {})
    }
}
