package com.titan.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The tinted grounds a quest's mark is drawn on, one per metric, reached through [TitanTheme.quest].
 *
 * @property sessions the ground for a quest counting workouts finished.
 * @property onSessions the glyph drawn on [sessions].
 * @property records the ground for a quest counting personal records.
 * @property onRecords the glyph drawn on [records].
 * @property volume the ground for a quest counting kilograms moved.
 * @property onVolume the glyph drawn on [volume].
 */
@Immutable
data class TitanQuestColors(
    val sessions: Color,
    val onSessions: Color,
    val records: Color,
    val onRecords: Color,
    val volume: Color,
    val onVolume: Color,
)

internal val TitanLightQuestColors = TitanQuestColors(
    sessions = Color(0xFFDDEFE9),
    onSessions = Color(0xFF12503F),
    records = Color(0xFFF8EACC),
    onRecords = Color(0xFF6A4703),
    volume = Color(0xFFE6DEF3),
    onVolume = Color(0xFF3A1F63),
)

internal val TitanDarkQuestColors = TitanQuestColors(
    sessions = Color(0xFF0F332A),
    onSessions = Color(0xFF6FD3B8),
    records = Color(0xFF382A08),
    onRecords = Color(0xFFF2C14E),
    volume = Color(0xFF342553),
    onVolume = Color(0xFFB9A2E4),
)
