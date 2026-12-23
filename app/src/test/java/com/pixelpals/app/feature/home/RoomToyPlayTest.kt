package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class RoomToyPlayTest {
    @Test fun firstPounceHeadsTowardTheYarnFromEveryColumn() {
        for (stage in PetStage.entries) for (column in 0..4) for (seed in 1..16) {
            val slot = 137.5f + 175f * column
            val start = GingerYarnPlay.standX(slot, stage)
            val play = GingerYarnPlay(start, 650f, slot, Random(seed), roomStage = stage)
            repeat(60) {
                play.advance(.02f)
                if (play.phase == GingerYarnPlay.Phase.POUNCE) {
                    assertEquals(slot < start, play.facingLeft)
                    assertTrue(kotlin.math.abs(play.x - slot) <= kotlin.math.abs(start - slot))
                }
            }
        }
    }

    @Test fun rapidTapsCannotStackOrMoveTheLandingPoint() {
        for (stage in PetStage.entries) {
            val corgi = CorgiBallPlay(312.5f, 608.5f, stage)
            val reference = CorgiBallPlay(312.5f, 608.5f, stage)
            val ginger = GingerYarnPlay(500f, 600f, 675f, Random(45), kitten = stage == PetStage.BABY)
            val untouched = GingerYarnPlay(500f, 600f, 675f, Random(45), kitten = stage == PetStage.BABY)
            var maxBall = 0f
            var maxYarn = 0f
            repeat(1400) {
                corgi.tapBall()
                ginger.tapBall()
                corgi.advance(.016f)
                reference.advance(.016f)
                ginger.advance(.016f)
                untouched.advance(.016f)
                assertEquals(reference.x, corgi.x)
                assertEquals(reference.ballX, corgi.ballX)
                assertEquals(untouched.x, ginger.x)
                assertEquals(untouched.ballX, ginger.ballX)
                val ball = reference.ballY - corgi.ballY
                val yarn = untouched.ballCenterY(608f) - ginger.ballCenterY(608f)
                assertTrue(ball in 0f..48.01f && yarn in 0f..30.01f)
                maxBall = maxOf(ball, maxBall)
                maxYarn = maxOf(yarn, maxYarn)
            }
            assertTrue(maxBall > 47f && maxYarn > 29f)
            assertTrue(corgi.isDone && ginger.phase == GingerYarnPlay.Phase.DONE)
            assertEquals(corgi.slotY, corgi.ballY)
            assertEquals(608f, ginger.ballCenterY(608f))
        }
    }

    @Test fun invitationsWaitForWakeAndCanBeCancelled() {
        for (scheduled in listOf(false, true)) for (cancel in listOf(false, true)) {
            val motion = CompanionMotion()
            motion.context = CompanionIntentContext(hasBed = false)
            if (scheduled) motion.advanceScheduledRest(true, .1f)
            else motion.beginIntent(CompanionIntent.REST)
            motion.approachToy()
            assertEquals(CompanionActivity.WAKE, motion.activity)
            repeat(8) { motion.advance(.1f, 250f, 500f, 1f, 0) }
            assertEquals(CompanionActivity.WAKE, motion.activity)
            if (cancel) motion.cancelToyApproach()
            repeat(6) { motion.advance(.1f, 250f, 500f, 1f, 0) }
            assertEquals(if (cancel) CompanionActivity.OBSERVE else CompanionActivity.APPROACH_TOY, motion.activity)
        }
    }
}
