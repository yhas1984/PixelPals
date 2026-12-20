package com.pixelpals.app.core.review

import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPromptPolicyTest {
    private val now: Long = 1_800_000_000_000L
    private val policy = ReviewPromptPolicy()

    @Test
    fun newUserWithinTwelveHoursIsNotEligible() {
        assertFalse(
            policy.isEligible(
                input(firstSeenAt = now - TimeUnit.HOURS.toMillis(11)),
                ReviewPromptState(),
                now,
                24,
            ),
        )
    }

    @Test
    fun usageAcrossTwoDaysCanBeEligibleAfterTwelveHours() {
        assertTrue(
            policy.isEligible(
                input(firstSeenAt = now - TimeUnit.HOURS.toMillis(12)),
                ReviewPromptState(),
                now,
                24,
            ),
        )
    }

    @Test
    fun unknownFirstSeenIsNeverEligible() {
        assertFalse(policy.isEligible(input(firstSeenAt = 0L), ReviewPromptState(), now, 24))
    }

    @Test
    fun returningUserAfterCareIsEligibleWithoutFormalAdoption() {
        // firstSeenAt comes from the first recorded session when the user
        // never renamed/adopted the pet: two days, three sessions, two days.
        assertTrue(
            policy.isEligible(
                input(moment = ReviewMoment.CARE_COMPLETED, ageDays = 2, bond = 8),
                ReviewPromptState(),
                now,
                24,
            ),
        )
    }

    @Test
    fun everyPositiveMomentCanBeEligible() {
        ReviewMoment.entries.forEach { moment ->
            assertTrue(
                moment.name,
                policy.isEligible(input(moment = moment), ReviewPromptState(), now, 24),
            )
        }
    }

    @Test
    fun tooFewSessionsOrDaysIsNotEligible() {
        assertFalse(policy.isEligible(input(sessionCount = 2), ReviewPromptState(), now, 24))
        assertFalse(policy.isEligible(input(distinctDays = 1), ReviewPromptState(), now, 24))
    }

    @Test
    fun lowBondIsNotEligible() {
        assertFalse(policy.isEligible(input(bond = 7), ReviewPromptState(), now, 24))
    }

    @Test
    fun blockedContextIsNeverEligible() {
        assertFalse(
            policy.isEligible(input(blockedContext = true), ReviewPromptState(), now, 24),
        )
    }

    @Test
    fun careStreakMomentStillRequiresThreeDayStreak() {
        assertFalse(
            policy.isEligible(
                input(moment = ReviewMoment.CARE_STREAK, careStreakDays = 2),
                ReviewPromptState(),
                now,
                24,
            ),
        )
        assertTrue(
            policy.isEligible(
                input(moment = ReviewMoment.CARE_STREAK, careStreakDays = 3),
                ReviewPromptState(),
                now,
                24,
            ),
        )
    }

    @Test
    fun repeatWaitsNinetyDays() {
        val tooSoon = ReviewPromptState(
            lastRequestedAt = now - TimeUnit.DAYS.toMillis(89),
            lastVersionCode = 23,
            requestCount = 1,
        )
        val ready = tooSoon.copy(lastRequestedAt = now - TimeUnit.DAYS.toMillis(90))
        assertFalse(policy.isEligible(input(), tooSoon, now, 24))
        assertTrue(policy.isEligible(input(), ready, now, 24))
    }

    @Test
    fun stopsAfterTwoRequests() {
        val state = ReviewPromptState(
            lastRequestedAt = now - TimeUnit.DAYS.toMillis(200),
            lastVersionCode = 20,
            requestCount = 2,
        )
        assertFalse(policy.isEligible(input(), state, now, 24))
    }

    @Test
    fun stalePositiveMomentIsIgnored() {
        assertFalse(
            policy.isEligible(
                input(eventAt = now - TimeUnit.HOURS.toMillis(25)),
                ReviewPromptState(),
                now,
                24,
            ),
        )
    }

    @Test
    fun usageTrackerCountsSessionsAndDistinctDays() {
        var state = ReviewUsageTracker.recordSession(ReviewUsageState(), now, dayKey = 10)
        assertEquals(1, state.sessionCount)
        assertEquals(1, state.distinctDays)
        assertEquals(now, state.firstSessionAt)

        // Foreground again five minutes later: same session, same day.
        state = ReviewUsageTracker.recordSession(
            state,
            now + TimeUnit.MINUTES.toMillis(5),
            dayKey = 10,
        )
        assertEquals(1, state.sessionCount)
        assertEquals(1, state.distinctDays)

        // Next day: new session and a second distinct day.
        state = ReviewUsageTracker.recordSession(
            state,
            now + TimeUnit.DAYS.toMillis(1),
            dayKey = 11,
        )
        assertEquals(2, state.sessionCount)
        assertEquals(2, state.distinctDays)
        assertEquals(now, state.firstSessionAt)
    }

    @Test
    fun bondMilestonesDetectStageCrossings() {
        assertTrue(BondMilestones.crossed(before = 8, after = 16))
        assertTrue(BondMilestones.crossed(before = 34, after = 35))
        assertFalse(BondMilestones.crossed(before = 16, after = 24))
        assertFalse(BondMilestones.crossed(before = 70, after = 78))
    }

    private fun input(
        moment: ReviewMoment = ReviewMoment.EXPEDITION_REWARD,
        ageDays: Long = 3,
        firstSeenAt: Long = now - TimeUnit.DAYS.toMillis(ageDays),
        sessionCount: Int = 3,
        distinctDays: Int = 2,
        bond: Int = 15,
        careStreakDays: Int = 3,
        eventAt: Long = now,
        blockedContext: Boolean = false,
    ) = ReviewPromptInput(
        moment = moment,
        firstSeenAt = firstSeenAt,
        sessionCount = sessionCount,
        distinctDays = distinctDays,
        bond = bond,
        careStreakDays = careStreakDays,
        eventAt = eventAt,
        blockedContext = blockedContext,
    )
}
