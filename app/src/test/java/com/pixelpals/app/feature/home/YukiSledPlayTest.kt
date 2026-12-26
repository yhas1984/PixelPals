package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class YukiSledPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    private fun runHill(stage: PetStage, spot: SignatureSpot, rhythm: SignatureRhythm, look: Boolean, tap: Float?): Float {
        val visit = SignatureVisit(PetType.YUKI, stage, spot, rhythm,
            FurnitureMemory(4, CompanionEmotion.EXCITED), aviator = look)
        val run = requireNotNull(visit.sled)
        val motion = CompanionMotion()
        val web = TelaHomeWeb()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.YUKI, stage)
        visit.start(motion, web)
        var offered = false
        var maxGap = 0f
        var prevX = run.railX
        var prevY = run.railY
        var prevActorX = run.actorX
        var prevBottom = run.bottom
        var landed = false
        var up = false
        var down = false
        for (tick in 1..2200) {
            visit.advance(.015f, motion, web, .87f, size)
            val near = if (spot.direction > 0) 0 else 4
            assertEquals(1f, run.decorationScale(4 - near, 0), 0f)
            if (run.snow >= .62f) {
                for (column in 0..4) assertEquals(0f, run.decorationScale(column, 2), 0f)
            }
            if (run.hill >= .62f) assertEquals(0f, run.decorationScale(near, 1), 0f)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (run.playing) {
                assertEquals(run.actorX, motion.x + visit.offsetX, .1f)
                assertEquals(run.bottom, motion.y - visit.lift, .1f)
                assertTrue(run.bottom - size * .84f > 12f)
                assertTrue(run.actorX in 100f..900f)
                assertTrue(hypot(run.railX - prevX, run.railY - prevY) < 21f)
                assertTrue(hypot(run.actorX - prevActorX, run.bottom - prevBottom) < 24f)
                if (run.passenger) {
                    assertEquals(run.seatX, run.actorX, .01f)
                    assertEquals(run.seatY, run.bottom - size * .04f, .01f)
                    assertEquals(run.width * YukiSledPlay.SEAT,
                        hypot(run.actorX - run.objectX, run.seatY - run.railY), .01f)
                    assertTrue(run.railX >= prevX - .01f)
                }
                if (run.flight > 0f && run.flight < 1f) {
                    assertTrue(run.passenger && run.railX > prevX)
                    maxGap = maxOf(maxGap, run.groundY - run.railY)
                    if (run.railY < prevY) up = true else down = true
                }
                if (run.active && run.seconds in 4.80f..5.40f) {
                    assertEquals(YukiSledPlay.FLAT, run.railY, .01f)
                    landed = true
                }
                prevX = run.railX
                prevY = run.railY
                prevActorX = run.actorX
                prevBottom = run.bottom
            }
            if (run.offering) {
                offered = true
                assertNotNull(visit.invitationLabel)
                assertFalse(visit.answerAt(run.flakeX + 80f, run.flakeY))
                if (tap != null && run.seconds >= tap) {
                    assertTrue(visit.answerAt(run.flakeX, run.flakeY))
                    assertTrue(visit.busyAt(run.flakeX, run.flakeY))
                    assertFalse(visit.answerAt(run.flakeX, run.flakeY))
                }
            } else {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
            }
        }
        assertTrue(offered && up && down && landed)
        assertTrue(maxGap > 100f)
        assertEquals(tap != null, run.boosted)
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        for (row in 0..2) for (column in 0..4) assertEquals(1f, run.decorationScale(column, row), 0f)
        assertEquals(spot.x, visit.objectX, .01f)
        assertEquals(500f, motion.x, .1f)
        assertEquals(650f, motion.y, .1f)
        return maxGap
    }

    @Test fun aJumpIsGuaranteedAndTheSingleBoostIncreasesClearance() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true)) {
            for (rhythm in SignatureRhythm.entries) {
                val automatic = runHill(stage, spot, rhythm, look, null)
                val boosted = runHill(stage, spot, rhythm, look, if (look) .22f else 1.89f)
                assertTrue(boosted - automatic > 45f)
            }
        }
    }

    @Test fun bothDirectionsHaveTheSameHeightAndAdultGetsMoreAir() {
        for (look in listOf(false, true)) {
            val heights = PetStage.entries.associateWith { stage ->
                val left = runHill(stage, rooms.first(), SignatureRhythm.CURIOUS, look, null)
                val right = runHill(stage, rooms[1], SignatureRhythm.CURIOUS, look, null)
                assertTrue(abs(left - right) < .1f)
                left
            }
            assertTrue(heights.getValue(PetStage.ADULT) > heights.getValue(PetStage.BABY) + 22f)
        }
    }
}
