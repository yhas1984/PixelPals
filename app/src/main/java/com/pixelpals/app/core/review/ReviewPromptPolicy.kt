package com.pixelpals.app.core.review

import java.util.concurrent.TimeUnit

/** Completed moments eligible for an optional invitation. Never a purchase, ad or error. */
enum class ReviewMoment {
    EXPEDITION_REWARD,
    TREASURE_DISCOVERY,
    CARE_STREAK,
    CARE_COMPLETED,
    MEMORY_UNLOCKED,
    BOND_MILESTONE,
    HOME_DECORATED,
    EVOLUTION,
    SHARED_RITUAL,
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
    val stopped: Boolean = false,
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

internal fun completedCareMoment(
    beforeBond: Int,
    afterBond: Int,
    unlockedMemory: Boolean,
    answeredRitual: Boolean,
    reachedStreak: Boolean,
): ReviewMoment = when {
    unlockedMemory -> ReviewMoment.MEMORY_UNLOCKED
    answeredRitual -> ReviewMoment.SHARED_RITUAL
    BondMilestones.crossed(beforeBond, afterBond) -> ReviewMoment.BOND_MILESTONE
    reachedStreak -> ReviewMoment.CARE_STREAK
    else -> ReviewMoment.CARE_COMPLETED
}

enum class ReviewDecision {
    STOPPED, BLOCKED, TOO_NEW, SESSIONS, DAYS, BOND, INVALID_TIME, EXPIRED, STREAK, LIMIT, COOLDOWN, READY,
}

class ReviewPromptPolicy(
    private val minimumAgeMs: Long = TimeUnit.HOURS.toMillis(24),
    private val minimumSessions: Int = 3,
    private val minimumDistinctDays: Int = 2,
    private val minimumBond: Int = 8,
    private val minimumRepeatDelayMs: Long = REPEAT_DELAY_MS,
    private val maximumRequests: Int = MAX_REQUESTS,
    private val positiveMomentLifetimeMs: Long = MOMENT_LIFETIME_MS,
) {
    fun isEligible(
        input: ReviewPromptInput,
        state: ReviewPromptState,
        now: Long,
        versionCode: Long,
    ): Boolean = evaluate(input, state, now) == ReviewDecision.READY

    fun evaluate(input: ReviewPromptInput, state: ReviewPromptState, now: Long): ReviewDecision = when {
        state.stopped -> ReviewDecision.STOPPED
        input.blockedContext -> ReviewDecision.BLOCKED
        input.eventAt <= 0L || now < input.eventAt -> ReviewDecision.INVALID_TIME
        now - input.eventAt > positiveMomentLifetimeMs -> ReviewDecision.EXPIRED
        state.requestCount >= maximumRequests -> ReviewDecision.LIMIT
        state.lastRequestedAt > 0L && now - state.lastRequestedAt < minimumRepeatDelayMs -> ReviewDecision.COOLDOWN
        input.firstSeenAt <= 0L || now - input.firstSeenAt < minimumAgeMs -> ReviewDecision.TOO_NEW
        input.sessionCount < minimumSessions -> ReviewDecision.SESSIONS
        input.distinctDays < minimumDistinctDays -> ReviewDecision.DAYS
        input.bond < minimumBond -> ReviewDecision.BOND
        input.moment == ReviewMoment.CARE_STREAK && input.careStreakDays < 3 -> ReviewDecision.STREAK
        else -> ReviewDecision.READY
    }

    companion object {
        const val MOMENT_LIFETIME_MS: Long = 72L * 60L * 60L * 1000L
        const val REPEAT_DELAY_MS: Long = 14L * 24L * 60L * 60L * 1000L
        const val MAX_REQUESTS: Int = 3
    }
}
