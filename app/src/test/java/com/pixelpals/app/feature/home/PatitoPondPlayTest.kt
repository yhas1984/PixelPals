package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class PatitoPondPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    @Test fun onlyTurnBelowWaterAndLandFacingTheRoom() {
        for (stage in PetStage.entries) for (spot in rooms) for (sailor in listOf(false, true))
            for (rhythm in SignatureRhythm.entries) {
                val visit = SignatureVisit(PetType.PATITO, stage, spot, rhythm, sailor = sailor)
                val play = requireNotNull(visit.pond)
                val motion = CompanionMotion()
                val web = TelaHomeWeb()
                val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.PATITO, stage)
                visit.start(motion, web)
                var previousLeft = spot.direction > 0
                var turns = 0
                var offers = 0
                var lastX: Float? = null
                val wet = mutableSetOf<Int>()
                val wings = mutableSetOf<Int>()
                for (tick in 1..1600) {
                    visit.advance(.025f, motion, web, 1f, size)
                    if (visit.phase == SignatureVisit.Phase.DONE) break
                    if (!play.playing) continue
                    assertEquals(play.x, motion.x + visit.offsetX, .01f)
                    lastX?.let { assertTrue(abs(play.x - it) < 20f) }
                    lastX = play.x
                    assertTrue(play.x in 85f..915f)
                    assertTrue(play.surface in 340f..710f)
                    if (play.mirrored != previousLeft) {
                        turns++
                        assertTrue(play.depth > .99f)
                        previousLeft = play.mirrored
                    }
                    if (play.swimming) {
                        wet.add(play.frame)
                        val waterY = motion.y + visit.floorOffset - visit.lift - size * .04f
                        if (play.depth == 0f) assertEquals(play.surface, waterY, 3.61f)
                    } else wings.add(play.frame)
                    if (play.offering) {
                        offers++
                        assertTrue(visit.invitationContains(play.bubbleX, play.bubbleY))
                        assertFalse(visit.invitationContains(play.bubbleX + 80f, play.bubbleY))
                        assertTrue(play.bubbleX in 65f..935f && play.bubbleY in 65f..695f)
                    } else assertFalse(visit.answerInvitation())
                    assertFalse(play.airborne)
                }
                assertEquals(1, turns)
                assertTrue(offers > 60)
                assertEquals(setOf(0, 1, 2, 3), wet)
                assertTrue(wings.containsAll(listOf(4, 5, 6, 7, 8, 9)))
                assertEquals(SignatureVisit.Phase.DONE, visit.phase)
                assertEquals(500f, motion.x, .1f)
                assertEquals(650f, motion.y, .1f)
                assertEquals(0f, visit.lift, .01f)
                assertFalse(play.answered)
            }
    }

    @Test fun aSinglePopAtEitherEndOfTheWindowGetsOneCompleteAgeSpecificReply() {
        for (stage in PetStage.entries) for (spot in rooms) for (whenToTap in listOf(3.19f, 5.26f)) {
            val visit = SignatureVisit(PetType.PATITO, stage, spot, SignatureRhythm.LIVELY,
                FurnitureMemory(4, CompanionEmotion.EXCITED))
            val play = requireNotNull(visit.pond)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.PATITO, stage)
            visit.start(motion, web)
            var high = 0f
            var jumps = 0
            var wasFlying = false
            for (tick in 1..1100) {
                visit.advance(if (tick % 2 == 0) .044f else .025f, motion, web, .87f, size)
                if (visit.phase == SignatureVisit.Phase.DONE) break
                if (play.offering && play.seconds >= whenToTap) {
                    val x = play.bubbleX
                    val y = play.bubbleY
                    assertTrue(visit.answerInvitation())
                    assertEquals(x, play.popX, .01f)
                    assertEquals(y, play.popY, .01f)
                }
                if (play.answered) {
                    assertFalse(visit.answerInvitation())
                    assertFalse(play.offering)
                    assertNull(visit.invitationLabel)
                    if (play.airborne && !wasFlying) jumps++
                    if (play.airborne) high = maxOf(high, play.surface - (motion.y + visit.floorOffset - visit.lift))
                    wasFlying = play.airborne
                }
            }
            assertTrue(play.answered)
            assertEquals(if (play.baby) 2 else 1, jumps)
            assertTrue(if (play.baby) high in 40f..65f else high > 105f)
            assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        }
    }
}
