package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class ImpBoxPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    private fun exercise(stage: PetStage, spot: SignatureSpot, rhythm: SignatureRhythm, look: Boolean, tap: Float?) {
        val hand = ImpReach(15f, 48f, if (stage == PetStage.BABY) 30f else 68f, 21f, look)
        val visit = SignatureVisit(PetType.DIABLILLO, stage, spot, rhythm,
            FurnitureMemory(4, CompanionEmotion.EXCITED), impReach = hand)
        val box = requireNotNull(visit.box)
        val motion = CompanionMotion()
        val web = TelaHomeWeb()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.DIABLILLO, stage)
        visit.start(motion, web)
        var crank = false
        var button = false
        var impact = false
        var offered = false
        var popped = false
        var lastX = box.x
        var lastY = box.y
        var progress = 0f
        for (tick in 1..2400) {
            visit.advance(.015f, motion, web, .87f, size)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (box.active) {
                assertTrue(visit.progress >= progress)
                progress = visit.progress
                if (spot.width < 160f) assertTrue(abs(spot.x - box.boxX) >= 150f)
                assertEquals(box.x, motion.x + visit.offsetX, .01f)
                assertEquals(box.y, motion.y - visit.lift - box.eyeHeight, .01f)
                assertTrue(hypot(box.x - lastX, box.y - lastY) < 21f)
                assertTrue(box.x in 110f..890f && box.y in 150f..565f)
                lastX = box.x
                lastY = box.y
                if (box.seconds in .6f..1.74f || box.seconds in 2.32f..2.48f) {
                    val winding = box.seconds < 2f
                    assertEquals(2, box.frame)
                    assertEquals(if (winding) box.knobX else box.buttonX, box.x - spot.direction * hand.gripX, .1f)
                    assertEquals(if (winding) box.knobY - 5f else box.buttonY, box.y + hand.gripY + box.arm, .1f)
                    if (winding) crank = true else button = true
                }
                if (box.spring > 1.1f) {
                    popped = true
                    assertEquals(1f, box.lid, .001f)
                }
                if (box.flying) {
                    assertTrue(box.answered)
                    assertTrue(box.starX in 70f..930f && box.starY in 55f..620f)
                    if (abs(box.reply - ImpBoxPlay.STRIKE) < .010f) {
                        assertEquals(if (visit.baby) 5 else 8, box.frame)
                        assertEquals(box.starX + spot.direction * 30f, box.x - spot.direction * hand.strikeX, 3f)
                        assertEquals(if (visit.baby) 162f else 288f, box.spin, 1f)
                        assertEquals(box.starY, box.y + hand.strikeY, 7f)
                        impact = true
                    }
                }
            }
            if (box.offering) {
                offered = true
                assertTrue(popped)
                assertEquals(if (visit.baby) 1f else 2f, box.turns, .01f)
                assertNotNull(visit.invitationLabel)
                assertFalse(visit.answerAt(box.starX + 80f, box.starY))
                if (tap != null && box.seconds >= tap) {
                    assertTrue(visit.invitationContains(box.starX, box.starY))
                    assertTrue(visit.answerAt(box.starX, box.starY))
                    assertFalse(visit.answerAt(box.starX, box.starY))
                    assertTrue(visit.busyAt(box.starX, box.starY))
                }
            } else {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
            }
        }
        assertTrue(crank && button && offered)
        assertTrue(progress > .98f)
        assertEquals(tap != null, box.answered)
        assertEquals(tap != null, impact)
        assertEquals(0f, box.lid, .001f)
        assertEquals(0f, box.spring, .001f)
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        assertEquals(500f, motion.x, .1f)
        assertEquals(650f, motion.y, .1f)
        assertEquals(0f, visit.lift, .01f)
        assertEquals(0f, visit.offsetX, .01f)
        assertEquals(spot.width, box.width, .01f)
        assertEquals(spot.floor, box.floor, .01f)
    }

    @Test fun earlyAndLateTapsReachTheCorrectHandOrFlameOnEitherSide() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (tap in listOf(3.92f, 6.43f)) exercise(stage, spot, SignatureRhythm.LIVELY, look, tap)
    }

    @Test fun theUnansweredBoxRetractsAndClosesAtEveryPace() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (rhythm in SignatureRhythm.entries) exercise(stage, spot, rhythm, look, null)
    }
}
