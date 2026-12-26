package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class AngelHarpPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    private fun exercise(stage: PetStage, spot: SignatureSpot, rhythm: SignatureRhythm, look: Boolean, chosen: Int?) {
        val hand = if (stage == PetStage.BABY) AngelReach(42f, 9f, look) else AngelReach(57f, if (look) 11f else 8f, look)
        val visit = SignatureVisit(PetType.ANGEL, stage, spot, rhythm,
            FurnitureMemory(4, CompanionEmotion.EXCITED), angelReach = hand)
        val harp = requireNotNull(visit.harp)
        val motion = CompanionMotion()
        val web = TelaHomeWeb()
        val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.ANGEL, stage)
        visit.start(motion, web)
        val contacts = linkedSetOf<Int>()
        var offered = false
        var sawFinish = false
        var lastX = harp.x
        var lastY = harp.y
        var progress = 0f
        for (tick in 1..2400) {
            visit.advance(.015f, motion, web, .87f, size)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (harp.active) {
                assertTrue(visit.progress >= progress)
                progress = visit.progress
                if (spot.width < 160f) assertTrue(abs(spot.x - harp.harpX) >= 150f)
                assertEquals(harp.x, motion.x + visit.offsetX, .01f)
                assertEquals(harp.y, motion.y - visit.lift - harp.eyeHeight, .01f)
                assertTrue(hypot(harp.x - lastX, harp.y - lastY) < 21f)
                assertTrue(harp.x in 110f..890f && harp.y in 150f..565f)
                lastX = harp.x
                lastY = harp.y
                for (i in 0 until harp.count) {
                    if (abs(harp.age(i)) > .010f) continue
                    val pin = harp.stringAt(i)
                    assertEquals(7, harp.frame)
                    assertEquals(0f, harp.bend, .001f)
                    val pull = harp.deflection(pin) * harp.harpWidth / 192f
                    assertEquals(harp.stringX(pin) + spot.direction * pull, harp.x - spot.direction * hand.dx, .75f)
                    assertEquals(harp.stringY(pin), harp.y + hand.dy, .25f)
                    contacts.add(i)
                }
                if (harp.reply > .46f && harp.frame == (if (chosen == null) 11 else 9)) sawFinish = true
            }
            if (harp.offering) {
                offered = true
                assertNotNull(visit.invitationLabel)
                assertFalse(visit.answerAt(500f, 400f))
                if (chosen != null && (!look || harp.seconds > 5.34f)) {
                    val x = harp.stringX(chosen)
                    val y = harp.stringY(chosen)
                    assertTrue(visit.answerAt(x, y))
                    assertEquals(chosen, harp.choice)
                    assertEquals(chosen, harp.stringAt(harp.leadCount))
                    assertFalse(visit.answerAt(x, y))
                    assertTrue(visit.busyAt(x, y))
                }
            } else {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
            }
        }
        assertTrue(offered && sawFinish)
        assertTrue(progress > .98f)
        assertEquals(chosen != null, harp.answered)
        assertEquals(if (visit.baby) 2 else 3, harp.leadCount)
        assertEquals(if (chosen == null) 0 else if (visit.baby) 2 else maxOf(chosen, 6 - chosen) + 1, harp.echoCount)
        assertEquals((0 until harp.count).toList(), contacts.toList())
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        assertEquals(500f, motion.x, .1f)
        assertEquals(650f, motion.y, .1f)
        assertEquals(0f, visit.lift, .01f)
        assertEquals(0f, visit.offsetX, .01f)
        assertEquals(spot.width, harp.harpWidth, .01f)
        assertEquals(spot.floor, harp.floor, .01f)
    }

    @Test fun eitherCornerAcceptsEveryStringOnceAndEchoesTheChoice() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (chosen in 0..6) exercise(stage, spot, SignatureRhythm.LIVELY, look, chosen)
    }

    @Test fun theUnansweredDuetClosesWithABowAtEveryPace() {
        for (stage in PetStage.entries) for (spot in rooms) for (look in listOf(false, true))
            for (rhythm in SignatureRhythm.entries) exercise(stage, spot, rhythm, look, null)
    }
}
