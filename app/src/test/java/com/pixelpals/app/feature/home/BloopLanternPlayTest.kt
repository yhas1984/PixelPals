package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class BloopLanternPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    private fun exercise(visit: SignatureVisit, stage: PetStage, callAt: Float?) {
        val play = requireNotNull(visit.lantern)
        val motion = CompanionMotion()
        val web = TelaHomeWeb()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
        visit.start(motion, web)
        var offers = 0
        var lastX = play.x
        var lastY = play.y
        var lastScale = 1f
        var lastReply = -1f
        val frames = mutableSetOf<Int>()
        for (tick in 1..1600) {
            visit.advance(if (tick % 2 == 0) .024f else .033f, motion, web, .87f, size)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (play.active) {
                assertEquals(play.x, motion.x + visit.offsetX, .01f)
                assertEquals(play.y, motion.y - visit.lift - play.eyeHeight, .01f)
                assertTrue(play.x in 65f..935f && play.y in 70f..706f)
                // Allow for the end of the vapor trail even in the bottom fallback slot.
                val belowEyes = if (visit.baby) 88f else 193f
                assertTrue("tail at ${play.y} scale=${play.scale}", play.y + belowEyes * play.scale < 756f)
                assertTrue(play.scale in .15f..1.001f && abs(play.scale - lastScale) < .10f)
                assertTrue(hypot(play.x - lastX, play.y - lastY) < 40f)
                lastX = play.x
                lastY = play.y
                lastScale = play.scale
                lastReply = play.reply
                frames.add(play.frame)
            }
            if (play.offering) {
                offers++
                assertEquals(1f, play.inside, .001f)
                assertTrue(abs(play.x - play.glassX) < play.spot.width * .05f)
                assertTrue(abs(play.y - play.glassY) < play.spot.width * .11f)
                assertNotNull(visit.invitationLabel)
                assertTrue(visit.invitationContains(play.glassX, play.glassY))
                assertFalse(visit.invitationContains(500f, 520f))
                if (callAt != null && play.seconds >= callAt) {
                    assertTrue(visit.answerInvitation())
                    assertFalse(visit.answerInvitation())
                    assertFalse(visit.invitationContains(play.glassX, play.glassY))
                }
            } else {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
            }
        }
        assertTrue(offers > 0)
        assertEquals(callAt != null, play.answered)
        assertEquals(visit.baby || visit.illusionist, 6 in frames)
        assertEquals(visit.baby && callAt != null, 5 in frames)
        assertTrue(frames.containsAll(listOf(0, 1, 2, 3)))
        assertTrue(lastReply > 2.45f)
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        assertEquals(500f, motion.x, .1f)
        assertEquals(650f, motion.y, .1f)
        assertEquals(1f, play.scale, .001f)
        assertEquals(0f, visit.lift, .01f)
        assertEquals(0f, visit.offsetX, .01f)
    }

    @Test fun anUnansweredVisitReturnsQuietlyAtEveryPace() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (rhythm in SignatureRhythm.entries)
                exercise(SignatureVisit(PetType.BLOOP, stage, spot, rhythm, illusionist = look), stage, null)
    }

    @Test fun anEarlyOrLateTapGetsOneFullReplyEvenAtTheFastestTempo() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (time in listOf(2.34f, 4.79f))
                exercise(SignatureVisit(PetType.BLOOP, stage, spot, SignatureRhythm.LIVELY,
                    FurnitureMemory(4, CompanionEmotion.EXCITED), illusionist = look), stage, time)
    }
}
