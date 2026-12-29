package com.titan.core.domain.model

/**
 * Everything finishing one session moved: the records it broke, the XP it paid, what it did to the streak, which
 * achievements it unlocked, which quests it completed and what the drop table handed over.
 *
 * @property sessionId the session this describes.
 * @property recordsBroken every personal record this session actually beat, one per [PrType] beaten per exercise.
 * @property xp every award banked, oldest first.
 * @property streak what the session did to the streak, or null if the streak step could not run.
 * @property achievementsUnlocked the milestones this run unlocked.
 * @property questsCompleted the quests this run completed, each with the period it was completed into.
 * @property lootDropped what the session's roll produced, or null for the ordinary session that produced nothing.
 * @property foodDropped the food the session paid, in the order drawn.
 * @property pet what the session did to the active pet, or null.
 * @property unlocked what the session's training newly unlocked for the titan, by key.
 * @property failures the steps that threw, in the order they were attempted.
 */
data class SessionProgression(
    val sessionId: Long,
    val recordsBroken: List<PersonalRecord> = emptyList(),
    val xp: List<XpGrant> = emptyList(),
    val streak: StreakUpdate? = null,
    val achievementsUnlocked: List<AchievementUnlock> = emptyList(),
    val questsCompleted: List<QuestCompletion> = emptyList(),
    val lootDropped: Collectible? = null,
    val foodDropped: List<Collectible> = emptyList(),
    val pet: PetGrowth? = null,
    val unlocked: Set<String> = emptySet(),
    val failures: List<SessionProgressionFailure> = emptyList(),
) {

    /** Points banked across every award in [xp]. */
    val xpAwarded: Int get() = xp.sumOf { it.award.awarded }

    /** The lifetime total after the last award, or null when nothing was awarded. */
    val totalXp: Long? get() = xp.lastOrNull()?.award?.totalXp

    /** The level held before the first of these awards, or null when none was made. */
    val levelBefore: Int? get() = xp.firstOrNull()?.award?.previousLevel

    /** The level held after the last of them, or null when none was made. */
    val levelAfter: Int? get() = xp.lastOrNull()?.award?.level

    /** Whether any award in this run crossed a level threshold. */
    val leveledUp: Boolean get() = xp.any { it.award.leveledUp }

    /** Whether every step ran. */
    val isComplete: Boolean get() = failures.isEmpty()
}

/** One [XpEvent] and what banking it was worth. */
data class XpGrant(
    val event: XpEvent,
    val award: XpAward,
)

/** A cascade step that threw, and what it threw. */
data class SessionProgressionFailure(
    val step: SessionProgressionStep,
    val cause: Throwable,
)

/** The steps of the post-session cascade, in the order they run. */
enum class SessionProgressionStep {

    /** Detect and write the records the session broke. */
    PR_DETECTION,

    /** Pay for the session, its sets and each record broken. */
    XP,

    /** Apply the session to the streak. */
    STREAK,

    /** Evaluate the catalogue and unlock what the session newly qualifies for. */
    ACHIEVEMENTS,

    /** Complete the quests the session's period has now met, and pay them. */
    QUESTS,

    /** Roll the finished session's drop table, and store whatever it produced. */
    LOOT,

    /** The active pet grows from the session's sets. */
    PET,

    /** Store the titan's places the user's training has newly earned. */
    UNLOCKS,
}
