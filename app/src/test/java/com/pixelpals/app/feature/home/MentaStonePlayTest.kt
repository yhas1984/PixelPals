package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class MentaStonePlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    private fun exercise(stage: PetStage, spot: SignatureSpot, rhythm: SignatureRhythm, look: Boolean, tap: Float?) {
        val baby = stage == PetStage.BABY
        val fit = MentaFit(if (look) 2f else -5f, if (baby) 117f else 143f, -44f, if (baby) 80f else 112f, look)
        val visit = SignatureVisit(PetType.MENTA, stage, spot, rhythm,
            FurnitureMemory(4, CompanionEmotion.EXCITED), mentaFit = fit)
        val stone = requireNotNull(visit.stone)
        val motion = CompanionMotion()
        val web = TelaHomeWeb()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.MENTA, stage)
        visit.start(motion, web)
        val crawl = mutableSetOf<Int>()
        var offered = false
        var tail = false
        var nose = false
        var lastX = 0f
        var lastY = 0f
        var seen = false
        var lastProgress = 0f
        for (tick in 1..2200) {
            visit.advance(.015f, motion, web, .87f, size)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (stone.playing) {
                assertEquals(stone.actorX, motion.x + visit.offsetX, .1f)
                assertEquals(stone.bottom, motion.y - visit.lift, .1f)
                if (stone.frame != 0) crawl.add(stone.frame)
            }
            if (stone.active) {
                assertTrue(visit.progress >= lastProgress)
                lastProgress = visit.progress
                assertTrue(stone.stoneX in 155f..845f && stone.ground >= stone.rim)
                if (stone.reveal == 1f && stone.reply < 1.65f) {
                    assertEquals(stone.perch, stone.ground, .04f)
                    assertEquals(stone.stoneX, stone.actorX, .04f)
                }
                if (stone.butterflyVisible) {
                    assertTrue(stone.butterflyX in 45f..955f && stone.butterflyY in 32f..700f)
                    if (seen) assertTrue(hypot(stone.butterflyX - lastX, stone.butterflyY - lastY) < 34f)
                    seen = true
                    lastX = stone.butterflyX
                    lastY = stone.butterflyY
                }
                if (stone.onTail) {
                    assertTrue(baby && stone.answered)
                    assertEquals(stone.tailX, stone.butterflyX, .01f)
                    assertEquals(stone.tailY, stone.butterflyY, .01f)
                    tail = true
                }
                if (stone.onNose) {
                    assertEquals(stone.noseX, stone.butterflyX, .01f)
                    assertEquals(stone.noseY, stone.butterflyY, .01f)
                    nose = true
                }
            }
            if (stone.offering) {
                assertNotNull(visit.invitationLabel)
                offered = true
                val x = stone.butterflyX
                val y = stone.butterflyY
                assertFalse(visit.answerAt(x + 75f, y))
                if (tap != null && stone.seconds >= tap) {
                    assertTrue(visit.answerAt(x, y))
                    assertTrue(visit.busyAt(x, y))
                    assertFalse(visit.answerAt(x, y))
                }
            } else {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
            }
        }
        assertTrue(offered && seen && lastProgress > .98f)
        assertEquals((4..11).toSet(), crawl)
        assertEquals(tap != null, nose)
        assertEquals(tap != null && baby, tail)
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        assertEquals(spot.x, visit.objectX, .01f)
        assertEquals(500f, motion.x, .1f)
        assertEquals(650f, motion.y, .1f)
    }

    @Test fun eitherSideOffersOneVisitWithTheTailOnlyForBabies() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (tap in listOf(2.78f, 5.13f)) exercise(stage, spot, SignatureRhythm.LIVELY, look, tap)
    }

    @Test fun uninterruptedBaskingEndsByItselfAtEveryPace() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (rhythm in SignatureRhythm.entries) exercise(stage, spot, rhythm, look, null)
    }
}
