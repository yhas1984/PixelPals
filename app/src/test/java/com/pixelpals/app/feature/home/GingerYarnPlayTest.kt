package com.pixelpals.app.feature.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Feline yarn play: every phase, both pounces and the return to the starting spot. */
class GingerYarnPlayTest {
    @Test fun visitsEveryPhaseWithTwoPouncesAndReturnsToStart() {
        val play = GingerYarnPlay(startX = 537.5f, startY = 548f, ballStartX = 437.5f)
        val seen = mutableSetOf<GingerYarnPlay.Phase>()
        var maxLift = 0f
        var guard = 0
        while (play.phase != GingerYarnPlay.Phase.DONE && guard++ < 3000) {
            seen += play.phase
            val phase = play.phase
            if (phase == GingerYarnPlay.Phase.LEAP_OUT || phase == GingerYarnPlay.Phase.LEAP_BACK) {
                assertTrue("pounces must be airborne", play.isAirborne)
                assertEquals("pounce clip", "pounce", play.clip)
                maxLift = maxOf(maxLift, play.startY - play.y)
            }
            if (phase == GingerYarnPlay.Phase.LAND_OUT || phase == GingerYarnPlay.Phase.LAND_BACK) {
                assertEquals("land clip", "land", play.clip)
                assertEquals("landing back on the floor", play.startY, play.y, 0.01f)
            }
            if (phase == GingerYarnPlay.Phase.CHASE_OUT || phase == GingerYarnPlay.Phase.CHASE_BACK) {
                assertEquals("chase clip", "walk", play.clip)
            }
            play.advance(1f / 60f)
        }
        seen += play.phase
        assertEquals(GingerYarnPlay.Phase.entries.toSet(), seen)
        assertTrue("Ginger must visibly jump", maxLift > 70f)
        assertEquals("ball returns to its slot", 437.5f, play.ballX, 0.01f)
        assertEquals("Ginger returns to her starting x", 537.5f, play.x, 0.01f)
        assertEquals("Ginger returns to her starting floor", 548f, play.y, 0.01f)
        assertTrue("ball stays inside the room", play.ballOutX in 100f..900f)
        assertFalse("the return chase faces the other way", play.facingLeft)
    }

    @Test fun ballRollsAwayFromGingerAndBackInsideTheRoom() {
        val play = GingerYarnPlay(startX = 137.5f, startY = 548f, ballStartX = 237.5f)
        var sawBallAway = false
        var guard = 0
        while (play.phase != GingerYarnPlay.Phase.DONE && guard++ < 3000) {
            if (play.phase == GingerYarnPlay.Phase.CHASE_OUT) {
                assertTrue("ball must leave its slot", play.ballX >= 237.5f)
                sawBallAway = true
            }
            assertTrue("ball stays inside the room", play.ballX in 100f..900f)
            play.advance(1f / 60f)
        }
        assertTrue(sawBallAway)
        assertEquals(237.5f, play.ballX, 0.01f)
    }
}