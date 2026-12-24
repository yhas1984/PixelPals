package com.pixelpals.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuietFrameTest {
    @Test fun eightHoursOfScheduledSleepKeepDreamsMovingAndStillWakeOnce() {
        val motion = CompanionMotion()
        repeat(8) { hour ->
            repeat(36_000) { motion.advanceScheduledRest(true, .1f) }
            assertEquals(CompanionActivity.REST, motion.activity)
            assertEquals("hour ${hour + 1}", (hour + 1) * 3600f, motion.elapsed, .01f)
        }
        val slept = motion.elapsed
        motion.advanceScheduledRest(false, .05f)
        assertEquals(CompanionActivity.WAKE, motion.activity)
        assertEquals(slept, motion.restElapsedBeforeWake, .001f)
        repeat(60) { motion.advanceScheduledWake(.05f) }
        assertEquals(CompanionActivity.OBSERVE, motion.activity)
    }

    @Test fun aLongFrameDuringSleepAndASecondDayKeepTheDreamCycle() {
        val motion = CompanionMotion()
        repeat(30) { motion.advanceScheduledRest(true, .1f) }
        motion.advanceSettledRest(14f / 60f)
        assertEquals(3f + 14f / 60f, motion.elapsed, .001f)
        repeat(864_000) { motion.advanceScheduledRest(true, .1f) }
        assertEquals(CompanionActivity.REST, motion.activity)
        assertEquals(80L, motion.quietFrameDelayMs())
        val before = motion.elapsed % 24f
        repeat(240) { motion.advanceScheduledRest(true, .1f) }
        assertEquals(before, motion.elapsed % 24f, .01f)
        assertEquals(80L, motion.quietFrameDelayMs())
    }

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
        assertEquals(80L, motion.quietFrameDelayMs())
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
        assertEquals(80L, motion.quietFrameDelayMs())
        motion.advanceScheduledRest(true, .08f, bedX = 750f)
        assertEquals(CompanionActivity.WAKE, motion.activity)
        assertEquals(0L, motion.quietFrameDelayMs())
    }
}
