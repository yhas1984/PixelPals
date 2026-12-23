package com.pixelpals.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuietFrameTest {
    @Test fun onlyPlantedObservationAndSettledSleepSlowDown() {
        val motion = CompanionMotion()
        assertEquals(0L, motion.quietFrameDelayMs())
        motion.settleWithoutMovement(false)
        assertEquals(0L, motion.quietFrameDelayMs())
        repeat(5) { motion.advance(.1f, 500f, 500f, 1f, 60) }
        assertEquals(25L, motion.quietFrameDelayMs())
        motion.visitSpot(.1f)
        assertEquals(0L, motion.quietFrameDelayMs())
        repeat(24) { motion.advanceScheduledRest(true, .1f) }
        assertEquals(0L, motion.quietFrameDelayMs())
        repeat(2) { motion.advanceScheduledRest(true, .1f) }
        assertEquals(64L, motion.quietFrameDelayMs())
        motion.advanceScheduledRest(false, .05f)
        assertEquals(CompanionActivity.WAKE, motion.activity)
        assertEquals(0L, motion.quietFrameDelayMs())
    }

    @Test fun gingerKeepsFullRateUntilSeatedAndWakesWhenBedMoves() {
        val motion = CompanionMotion(gingerPostures = true, gingerRestArtwork = true)
        motion.finishExcursion(false)
        while (motion.gingerPostureTransition != null) {
            assertEquals(0L, motion.quietFrameDelayMs())
            motion.advance(.05f, 500f, 500f, 1f, 60)
            check(motion.elapsed < 3f)
        }
        assertEquals(0L, motion.quietFrameDelayMs())
        repeat(40) { motion.advanceScheduledRest(true, .08f) }
        assertEquals(64L, motion.quietFrameDelayMs())
        motion.advanceScheduledRest(true, .08f, bedX = 750f)
        assertEquals(CompanionActivity.WAKE, motion.activity)
        assertEquals(0L, motion.quietFrameDelayMs())
    }
}
