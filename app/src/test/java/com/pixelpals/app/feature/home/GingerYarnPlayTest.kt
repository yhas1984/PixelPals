package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reactive yarn play: hits move the ball, chases follow it and hops land randomly. */
class GingerYarnPlayTest {
    @Test fun roomHopsClearTheYarnBetweenHitsAndAtTheEnd() {
        val slots = listOf(525f, 137.5f, 312.5f, 487.5f, 662.5f, 837.5f)
        for (stage in PetStage.entries) for (slot in slots) for (seed in 1..48) {
            val play = GingerYarnPlay(GingerYarnPlay.standX(slot, stage), 620f, slot,
                Random(seed), roomStage = stage)
            var steps = 0
            var landings = 0
            while (play.phase != GingerYarnPlay.Phase.DONE && steps++ < 1000) {
                val before = play.phase
                play.advance(.04f)
                if (before == GingerYarnPlay.Phase.HOP && play.phase == GingerYarnPlay.Phase.HOP_LAND) {
                    landings++
                    assertTrue("$stage slot=$slot seed=$seed hop=$landings x=${play.x} ball=${play.ballX}",
                        abs(play.x - play.ballX) >= GingerYarnPlay.BALL_SIDE_OFFSET - .01f)
                }
            }
            assertEquals(GingerYarnPlay.Phase.DONE, play.phase)
            assertEquals(play.hitCount, landings)
            assertEquals(slot, play.ballX, .01f)
        }
    }

    @Test fun yarnNeverJumpsBackToItsSlotBetweenHits() {
        for (kitten in listOf(true, false)) for (seed in 1..16) {
            val slot = 608.5f
            val play = GingerYarnPlay(412.5f, 650f, 312.5f, Random(seed), kitten = kitten)
            var y = play.ballCenterY(slot)
            assertEquals(slot, y, .01f)
            repeat(1200) {
                play.advance(1f / 60f)
                val next = play.ballCenterY(slot)
                assertTrue("Unexpected vertical jump in ${play.phase}", abs(y - next) < 10f)
                y = next
            }
            assertEquals(GingerYarnPlay.Phase.DONE, play.phase)
            assertEquals(slot, y, .01f)
        }
    }
    private data class Trace(
        val hitCount: Int,
        val hopLandings: List<Float>,
        val landDeltas: List<Float>,
        val landMoves: List<Float>,
        val landStarts: List<Float>,
        val landTargets: List<Float>,
        val chaseGaps: List<Float>,
        val maxAir: Float,
        val maxBallLift: Float,
        val finalX: Float,
        val finalY: Float,
        val finalBallX: Float,
        val occurrences: Map<GingerYarnPlay.Phase, Int>,
    )

    private fun run(
        seed: Int,
        ballStartX: Float = 312.5f,
        startX: Float = 412.5f,
        startY: Float = 548f,
    ): Trace {
        val play = GingerYarnPlay(startX, startY, ballStartX, Random(seed))
        val occurrences = mutableMapOf<GingerYarnPlay.Phase, Int>()
        val hopLandings = mutableListOf<Float>()
        val landDeltas = mutableListOf<Float>()
        val landMoves = mutableListOf<Float>()
        val landStarts = mutableListOf<Float>()
        val landTargets = mutableListOf<Float>()
        val chaseGaps = mutableListOf<Float>()
        var maxAir = 0f
        var maxBallLift = 0f
        var landStartBall = 0f
        var lastPhase: GingerYarnPlay.Phase? = null
        var frames = 0
        while (play.phase != GingerYarnPlay.Phase.DONE && frames++ < 4000) {
            val phase = play.phase
            if (phase != lastPhase) {
                occurrences[phase] = (occurrences[phase] ?: 0) + 1
                if (phase == GingerYarnPlay.Phase.LAND_HIT) {
                    landStartBall = play.ballX
                    landStarts += play.ballX
                }
                lastPhase = phase
            }
            assertTrue("pet x out of bounds (seed $seed): ${play.x}", play.x in 140f..860f)
            assertTrue("ball x out of bounds (seed $seed): ${play.ballX}", play.ballX in 100f..900f)
            if (play.isAirborne) {
                assertEquals("airborne clip (seed $seed, $phase)", "pounce", play.clip)
                maxAir = maxOf(maxAir, startY - play.y)
            } else {
                assertEquals("pet on the floor in $phase (seed $seed)", startY, play.y, .02f)
            }
            maxBallLift = maxOf(maxBallLift, play.ballLift)
            val before = play.phase
            play.advance(1f / 60f)
            if (before == GingerYarnPlay.Phase.LAND_HIT && play.phase != GingerYarnPlay.Phase.LAND_HIT) {
                landMoves += abs(play.ballX - landStartBall)
            }
            if (before == GingerYarnPlay.Phase.CHASE && play.phase != GingerYarnPlay.Phase.CHASE) {
                landDeltas += abs(play.ballX - landStartBall)
                landTargets += play.ballX
                chaseGaps += abs(play.ballX - play.x)
            }
            if (before == GingerYarnPlay.Phase.HOP_LAND && play.phase != GingerYarnPlay.Phase.HOP_LAND) {
                hopLandings += play.x
            }
        }
        assertEquals("routine must finish (seed $seed)", GingerYarnPlay.Phase.DONE, play.phase)
        occurrences[play.phase] = (occurrences[play.phase] ?: 0) + 1
        assertEquals("all hits completed (seed $seed)", play.hitCount, play.hitsDone)
        return Trace(
            play.hitCount, hopLandings, landDeltas, landMoves, landStarts, landTargets, chaseGaps, maxAir, maxBallLift,
            play.x, play.y, play.ballX, occurrences,
        )
    }

    @Test fun everyHitMovesTheBallThenGingerChasesAndHops() {
        for (seed in 1..16) {
            val trace = run(seed)
            assertTrue("2 or 3 hits (seed $seed): ${trace.hitCount}", trace.hitCount in 2..3)
            assertEquals("one random hop per hit (seed $seed)", trace.hitCount, trace.hopLandings.size)
            assertEquals("one ball reaction per hit (seed $seed)", trace.hitCount, trace.landDeltas.size)
            assertEquals("one immediate ball move per hit (seed $seed)", trace.hitCount, trace.landMoves.size)
            assertTrue(
                "the ball must move immediately at every hit (seed $seed): ${trace.landMoves}",
                trace.landMoves.all { it > 0f },
            )
            assertTrue(
                "intermediate knocks must be short and chaseable (seed $seed): starts=${trace.landStarts} targets=${trace.landTargets} deltas=${trace.landDeltas}",
                trace.landDeltas.dropLast(1).all { it in 60f..190f },
            )
            assertTrue(
                "the final return must stay inside that short range (seed $seed): ${trace.landDeltas}",
                trace.landDeltas.all { it > 0f && it <= 190f },
            )
            assertTrue(
                "the ball must end each chase at Ginger's side (seed $seed): gaps=${trace.chaseGaps} starts=${trace.landStarts} targets=${trace.landTargets}",
                trace.chaseGaps.all { it >= 100f },
            )
            assertTrue("the rolling ball should bounce a little (seed $seed)", trace.maxBallLift > 0f)
            assertTrue("jumps must get real air (seed $seed): ${trace.maxAir}", trace.maxAir > 70f)
            assertEquals("ball returns to its slot (seed $seed)", 312.5f, trace.finalBallX, .01f)
            assertEquals("pet lands on the floor (seed $seed)", 548f, trace.finalY, .01f)
            assertTrue("pet final x inside the room (seed $seed)", trace.finalX in 140f..860f)
            for (phase in listOf(
                GingerYarnPlay.Phase.CROUCH,
                GingerYarnPlay.Phase.POUNCE,
                GingerYarnPlay.Phase.LAND_HIT,
                GingerYarnPlay.Phase.CHASE,
                GingerYarnPlay.Phase.HOP,
                GingerYarnPlay.Phase.HOP_LAND,
            )) {
                assertEquals("$phase count (seed $seed)", trace.hitCount, trace.occurrences[phase])
            }
            assertEquals("DONE count (seed $seed)", 1, trace.occurrences[GingerYarnPlay.Phase.DONE])
        }
    }

    @Test fun randomDestinationsDifferBetweenSeedsAndRepeatWithTheSameSeed() {
        assertEquals("same seed must replay the same path", run(11), run(11))
        val first = run(11)
        val second = run(12)
        assertTrue(
            "different seeds should choose different hops or hits",
            first.hopLandings != second.hopLandings || first.landDeltas != second.landDeltas,
        )
        assertTrue("Ginger should sometimes finish away from her start", (1..8).any { run(it).finalX != 412.5f })
    }

    @Test fun ballKeepsRollingWhileGingerChasesIt() {
        val play = GingerYarnPlay(412.5f, 548f, 312.5f, Random(11))
        var guard = 0
        while (play.phase != GingerYarnPlay.Phase.CHASE && guard++ < 1000) play.advance(1f / 60f)
        assertEquals(GingerYarnPlay.Phase.CHASE, play.phase)
        assertTrue("the hit must already have moved the ball", abs(play.ballX - 312.5f) > 20f)
        val chaseStartBall = play.ballX
        while (play.phase == GingerYarnPlay.Phase.CHASE && guard++ < 2000) play.advance(1f / 60f)
        assertTrue("the ball must keep rolling during the chase", abs(play.ballX - chaseStartBall) > 10f)
    }

    @Test fun ballNearEitherWallStillReactsAndReturnsToItsSlot() {
        for (seed in 1..6) {
            val left = run(seed, ballStartX = 137.5f, startX = 237.5f)
            assertEquals("left slot (seed $seed)", 137.5f, left.finalBallX, .01f)
            assertTrue("left intermediate hits move the ball (seed $seed): ${left.landDeltas} starts=${left.landStarts} targets=${left.landTargets}", left.landDeltas.dropLast(1).all { it >= 60f } && left.landDeltas.last() > 0f)
            val right = run(seed, ballStartX = 837.5f, startX = 737.5f)
            assertEquals("right slot (seed $seed)", 837.5f, right.finalBallX, .01f)
            assertTrue("right intermediate hits move the ball (seed $seed): ${right.landDeltas} starts=${right.landStarts} targets=${right.landTargets}", right.landDeltas.dropLast(1).all { it >= 60f } && right.landDeltas.last() > 0f)
        }
    }
}
