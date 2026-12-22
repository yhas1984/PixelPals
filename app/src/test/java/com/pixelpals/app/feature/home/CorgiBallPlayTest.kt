package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class CorgiBallPlayTest {
    @Test fun allFifteenSlotsReturnTheBallWithoutFootSlidingOrTeleports() {
        for (stage in PetStage.entries) for (fps in listOf(30, 60, 120)) {
            for (row in 0..2) for (column in 0..4) {
                val play = CorgiBallPlay(137.5f + 175f * column, 402.5f + 103f * row, stage)
                val frames = mutableSetOf<Int>()
                val origin = play.x
                var farthest = 0f
                val initialHeading = play.facingLeft
                var turns = 0
                repeat(fps * 10) {
                    if (play.isDone) return@repeat
                    val lastX = play.x
                    val heading = play.facingLeft
                    val lastBall = play.ballX
                    play.advance(1f / fps)
                    frames += play.frame(290f)
                    if (heading != play.facingLeft) {
                        turns++
                        assertEquals(lastX, play.x, .01f)
                    }
                    farthest = maxOf(farthest, abs(play.x - origin))
                    assertTrue("$stage $column $row at ${play.seconds}: ${play.x}, ${play.y}",
                        play.x in 140f..860f && play.y in 430f..680f)
                    assertTrue(play.ballX in 63.99f..936.01f)
                    assertTrue(abs(play.x - lastX) <= 521f / fps)
                    assertTrue(abs(play.ballX - lastBall) <= 761f / fps)
                }
                assertTrue(play.isDone)
                assertEquals(2, turns)
                assertTrue(farthest >= 200f)
                assertEquals(initialHeading, play.facingLeft)
                assertEquals(play.slotX, play.ballX, .01f)
                assertEquals(play.slotY, play.ballY, .01f)
                assertEquals(origin, play.x, .01f)
                assertEquals(0, play.frame(290f))
                assertTrue(frames.containsAll(listOf(2, 3, 10, 11, 12, 13, 20, 21, 22)))
            }
        }
    }

    @Test fun seatedGingerAlternatesTiltAndGroomWithoutUsingLegacyFrames() {
        val clips = listOf("curious", "groom")
        val expressions = HomeExpressions(com.pixelpals.app.core.domain.PetType.GINGER,
            PetStage.ADULT, com.pixelpals.app.core.motion.SeededPetRandom(6)) { if (it in clips) 1f else 0f }
        val motion = CompanionMotion(gingerPostures = true)
        val seen = mutableListOf<String>()
        repeat(300) {
            if (expressions.advance(.1f, motion, 25) && expressions.seconds == 0f) seen += requireNotNull(expressions.clip)
        }
        assertEquals(clips, seen.take(2))
    }
}
