package com.pixelpals.app.feature.rewards

import com.pixelpals.app.database.RewardRecord
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneOffset

class RewardPolicyTest {
    private val now = RewardClock(4 * 86_400_000L, 3 * MINUTE, 6)
    private val record = RewardRecord("id", "coins:6", 6, "COINS", null, 6,
        wall = now.wall + 9 * MINUTE, elapsed = MINUTE, boot = 6)
    private val open = RewardStatus(false, 0, false, 0, 0, 0, null, false, true)

    @Test fun videoHintsOnlyPromoteAnAvailableDailyReward() {
        assertTrue(open.canPromoteVideo(true, true, 0, 0))
        assertTrue(open.copy(experienceTaken = true).canPromoteVideo(true, true, -1, 0))
        assertFalse(open.canPromoteVideo(false, true, 0, 0))
        assertFalse(open.canPromoteVideo(true, false, 0, 0))
        assertFalse(open.canPromoteVideo(true, true, 1, 0))
        assertFalse(open.canPromoteVideo(true, true, 0, 1))
        assertFalse(open.copy(coinVideosEarned = DAILY_COIN_VIDEOS).canPromoteVideo(true, true, 0, 0))
        assertFalse(open.copy(busy = true).canPromoteVideo(true, true, 0, 0))
        assertFalse(open.copy(pause = 1).canPromoteVideo(true, true, 0, 0))
    }

    @Test fun dailyVideosHaveDistinctSlotsAndPreserveTheFirstAfterUpgrade() {
        val slots = (0 until DAILY_COIN_VIDEOS).map { RewardKind.COINS.slot(9, it) }
        assertEquals(5, DAILY_COIN_VIDEOS)
        assertEquals(30, DAILY_COIN_VIDEOS * RewardKind.COINS.amount)
        assertEquals("coins:9", slots.first())
        assertEquals(DAILY_COIN_VIDEOS, slots.distinct().size)
        assertFalse(RewardKind.COINS.slot(10) in slots)
        assertEquals(RewardKind.LOOK.slot(9), RewardKind.AURORA.slot(9, 2))
        assertEquals(RewardKind.INVITE.slot(0), RewardKind.INVITE.slot(9, 2))
    }

    @Test fun completedVideosPauseThenReopenOnlyBelowTheLimit() {
        for (earned in 0..DAILY_COIN_VIDEOS + 1) {
            val state = open.copy(coinVideosEarned = earned)
            assertFalse(state.copy(pause = 1).allows(RewardKind.COINS))
            assertEquals(earned < DAILY_COIN_VIDEOS, state.allows(RewardKind.COINS))
            assertEquals(earned < DAILY_COIN_VIDEOS, state.canPromoteVideo(true, true, 0, 0))
            assertTrue(state.allows(RewardKind.LOOK))
        }
    }

    @Test fun daysNeverMoveBackAndWaitUsesElapsedTime() {
        assertEquals(6L, now.day(record, ZoneOffset.UTC))
        assertEquals(8 * MINUTE, now.remaining(record, AD_PAUSE))
        assertEquals(AD_PAUSE, now.copy(boot = 7).remaining(record, AD_PAUSE))
        assertEquals(0L, now.copy(boot = 7, wall = record.wall + AD_PAUSE).remaining(record, AD_PAUSE))
    }

    @Test fun anInvitationIsIndependentFromDailyAds() {
        val spent = open.copy(busy = true, pause = AD_PAUSE, experienceTaken = true, coinVideosEarned = DAILY_COIN_VIDEOS)
        assertTrue(spent.allows(RewardKind.INVITE))
        assertFalse(open.copy(invited = true).allows(RewardKind.INVITE))
        assertTrue(open.copy(invited = true).allows(RewardKind.COINS))
        assertEquals(RewardKind.INVITE.slot(0), RewardKind.INVITE.slot(8))
    }

    @Test fun experiencesShareOneSlotButNotCoins() {
        assertEquals(RewardKind.LOOK.slot(3), RewardKind.AURORA.slot(3))
        assertNotEquals(RewardKind.LOOK.slot(3), RewardKind.COINS.slot(3))
        assertFalse(open.copy(remaining = 1).allows(RewardKind.AURORA))
        assertFalse(open.copy(experienceTaken = true).allows(RewardKind.LOOK))
        assertTrue(open.copy(remaining = 1, experienceTaken = true).allows(RewardKind.COINS))
        assertTrue(open.copy(coinVideosEarned = DAILY_COIN_VIDEOS).allows(RewardKind.LOOK))
        assertFalse(open.copy(pause = 1).allows(RewardKind.COINS))
        assertFalse(open.copy(repeatWait = 1).allows(RewardKind.LOOK))
        assertTrue(open.copy(repeatWait = 1).allows(RewardKind.AURORA))
        assertFalse(open.copy(canTryLook = false).allows(RewardKind.LOOK))
    }
}
