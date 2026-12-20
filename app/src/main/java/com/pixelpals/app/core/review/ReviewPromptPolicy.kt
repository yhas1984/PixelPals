package com.pixelpals.app.core.review

import java.util.concurrent.TimeUnit

/**
 * Positive, user-initiated moments after which the official Google Play
 * in-app review flow may be requested. Every moment is a completed success:
 * never an error, a purchase, an ad, or a first-run screen. There is no
 * satisfaction pre-question and no incentive of any kind; Google decides
 * whether the card is actually shown (undisclosed quota) and never reports
 * whether the user rated, so nothing in the app may branch on the outcome.
 */
enum class ReviewMoment {
    EXPEDITION_REWARD,
    TREASURE_DISCOVERY,
    CARE_STREAK,
    CARE_COMPLETED,
    MEMORY_UNLOCKED,
    BOND_MILESTONE,
    HOME_DECORATED,
}

data class ReviewPromptInput(
    val moment: ReviewMoment,
    /**
     * Earliest moment we know this user: formal adoption when it exists,
     * otherwise the first recorded app session. Zero means unknown.
     */
    val firstSeenAt: Long,
    val sessionCount: Int = 0,
    val distinctDays: Int = 0,
    val bond: Int,
    val careStreakDays: Int,
    val eventAt: Long,
    /** True when the moment follows an error, a purchase or an ad. */
    val blockedContext: Boolean = false,
    /** Companion that triggered the moment; used to retry a skipped expiring moment. */
    val petId: String = "",
)

data class ReviewPromptState(
    val lastRequestedAt: Long = 0L,
    val lastVersionCode: Long = 0L,
    val requestCount: Int = 0,
)

/** Local, privacy-light usage counters used only to time the prompt. */
data class ReviewUsageState(
    val firstSessionAt: Long = 0L,
    val lastSessionAt: Long = 0L,
    val sessionCount: Int = 0,
    val distinctDays: Int = 0,
    val lastDayKey: Long = Long.MIN_VALUE,
)

/**
 * Pure session accounting: a new session starts when the app returns to the
 * foreground after [sessionGapMs]; distinct days are counted by the caller's
 * local day key so no timezone logic lives here.
 */
object ReviewUsageTracker {
    val sessionGapMs: Long = TimeUnit.MINUTES.toMillis(30)

    fun recordSession(state: ReviewUsageState, now: Long, dayKey: Long): ReviewUsageState {
        if (now <= 0L) return state
        val isNewSession: Boolean =
            state.lastSessionAt <= 0L || now - state.lastSessionAt >= sessionGapMs
        return state.copy(
            firstSessionAt = if (state.firstSessionAt > 0L) state.firstSessionAt else now,
            lastSessionAt = if (isNewSession) now else state.lastSessionAt,
            sessionCount = if (isNewSession) state.sessionCount + 1 else state.sessionCount,
            distinctDays = when {
                state.distinctDays == 0 -> 1
                dayKey != state.lastDayKey -> state.distinctDays + 1
                else -> state.distinctDays
            },
            lastDayKey = dayKey,
        )
    }
}

/** Bond levels the app already celebrates as stages (12 / 35 / 70). */
object BondMilestones {
    val levels: List<Int> = listOf(12, 35, 70)

    fun crossed(before: Int, after: Int): Boolean =
        levels.any { level -> before < level && after >= level }
}

class ReviewPromptPolicy(
    // Two distinct days are still required; 12 h avoids asking within a single burst.
    private val minimumAgeMs: Long = TimeUnit.HOURS.toMillis(12),
    private val minimumSessions: Int = 3,
    private val minimumDistinctDays: Int = 2,
    private val minimumBond: Int = 8,
    private val minimumRepeatDelayMs: Long = TimeUnit.DAYS.toMillis(90),
    private val maximumRequests: Int = 2,
    private val positiveMomentLifetimeMs: Long = TimeUnit.HOURS.toMillis(24),
) {
    fun isEligible(
        input: ReviewPromptInput,
        state: ReviewPromptState,
        now: Long,
        versionCode: Long,
    ): Boolean {
        if (input.blockedContext) return false
        if (input.firstSeenAt <= 0L || now < input.firstSeenAt) return false
        if (now - input.firstSeenAt < minimumAgeMs) return false
        if (input.sessionCount < minimumSessions) return false
        if (input.distinctDays < minimumDistinctDays) return false
        if (input.bond < minimumBond) return false
        if (input.eventAt <= 0L || now < input.eventAt) return false
        if (now - input.eventAt > positiveMomentLifetimeMs) return false
        if (input.moment == ReviewMoment.CARE_STREAK && input.careStreakDays < 3) return false
        if (state.requestCount >= maximumRequests) return false
        if (state.lastRequestedAt > 0L && now - state.lastRequestedAt < minimumRepeatDelayMs) return false
        return true
    }
}
