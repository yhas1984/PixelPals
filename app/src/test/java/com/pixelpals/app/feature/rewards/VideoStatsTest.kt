package com.pixelpals.app.feature.rewards

import com.pixelpals.app.database.RewardRecord
import com.pixelpals.app.feature.rewards.VideoStep.*
import org.junit.Assert.*
import org.junit.Test

class VideoStatsTest {
    private fun attempt(vararg events: VideoStep, kind: RewardKind = RewardKind.COINS): VideoAttempt =
        events.foldIndexed(VideoAttempt(1, "test", kind, false, receipt = "one")) { i, row, step ->
            row.add(VideoMark(step, i + 1L))
        }

    private val paid = RewardRecord("one", "slot", 1, "COINS", null, 6, state = "PAID",
        wall = 100, elapsed = 80, boot = 1)

    @Test fun distinguishLoadCodesFromShowFailure() {
        assertEquals(INVALID_REQUEST, videoLoadStep(1))
        assertEquals(NETWORK, videoLoadStep(2))
        assertEquals(NO_FILL, videoLoadStep(3))
        assertEquals(LOAD_ERROR, videoLoadStep(1234))
        val failed = attempt(REQUEST, LOADED, SHOW).add(VideoMark(SHOW_ERROR, 50L, 3))
        assertEquals(SHOW_ERROR, failed.outcome)
        assertFalse(NO_FILL in failed)
    }

    @Test fun cancellationsAndInitFailuresAreNotRequests() {
        val stats = VideoStats(listOf(attempt(BLOCKED), attempt(CANCELLED), attempt(ACCESS_CHANGED),
            attempt(INIT_TIMEOUT), attempt(REQUEST, NO_FILL), attempt(REQUEST, LOAD_TIMEOUT)))
        assertEquals(6, stats.count(TAP))
        assertEquals(2, stats.cancellations)
        assertEquals(2, stats.count(REQUEST))
        assertEquals(3, stats.errors)
        assertEquals(0, stats.count(SHOWN))
    }

    @Test fun shownIsNotAnImpressionOrAnEarnedReward() {
        val stats = VideoStats(listOf(attempt(REQUEST, LOADED, MISMATCH), attempt(REQUEST, LOADED, SHOW, SHOW_ERROR),
            attempt(REQUEST, LOADED, SHOW, SHOWN, CLOSED)))
        assertEquals(3, stats.count(LOADED))
        assertEquals(1, stats.count(SHOWN))
        assertEquals(0, stats.count(IMPRESSION))
        assertEquals(1, stats.closedEarly)
        assertEquals(2, stats.errors)
        assertEquals(0, stats.count(EARNED))
        assertEquals(0, stats.coins)
    }

    @Test fun duplicatesAndDismissalCannotCountTwiceOrOverrideSettlement() {
        val row = attempt(REQUEST, LOADED, SHOWN, SHOWN, IMPRESSION, IMPRESSION, EARNED, EARNED, PAID, CLOSED)
            .reconcile(paid, true).reconcile(paid, true)
        val stats = VideoStats(listOf(row))
        assertEquals(PAID, row.outcome)
        assertEquals(1, row.marks.count { it.step == IMPRESSION })
        assertEquals(1, row.marks.count { it.step == PAID })
        assertEquals(6, stats.coins)
        assertEquals(0, stats.closedEarly)
        assertEquals(0, stats.pending)
    }

    @Test fun onlyMatchingRecordsCanConfirmDeliveryAfterRestart() {
        val row = attempt(REQUEST, LOADED, RESERVED, SHOWN, EARNED, SAVE_RETRY, CLOSED)
        assertTrue(row.pending)
        assertEquals(INTERRUPTED, row.reconcile(null, true).outcome)
        assertEquals(INTERRUPTED, row.reconcile(paid.copy(token = "other"), true).outcome)
        assertEquals(INTERRUPTED, row.reconcile(paid.copy(kind = "LOOK"), true).outcome)
        val pending = row.reconcile(paid.copy(state = "EARNED"), true)
        assertTrue(pending.pending)
        assertFalse(PAID in pending)
        val recovered = pending.reconcile(paid, true)
        assertFalse(recovered.pending)
        assertEquals(6, recovered.amount)
        assertNull(recovered.marks.last().ms)
        assertEquals(1, VideoStats(listOf(recovered)).errors)
    }

    @Test fun passesDoNotInflateCoinsAndClosedAdsAreNotInterrupted() {
        val pass = attempt(REQUEST, EARNED, CLOSED, kind = RewardKind.LOOK)
            .reconcile(paid.copy(kind = "LOOK", amount = 30), true)
        val stats = VideoStats(listOf(pass, attempt(REQUEST, SHOWN, CLOSED).reconcile(null, true)))
        assertEquals(0, stats.coins)
        assertEquals(1, stats.count(PAID))
        assertEquals(1, stats.closedEarly)
        assertEquals(0, stats.count(INTERRUPTED))
        assertEquals(INTERRUPTED, attempt(REQUEST).reconcile(null, true).outcome)
        assertEquals(NO_FILL, attempt(REQUEST, NO_FILL).reconcile(null, true).outcome)
    }
}
