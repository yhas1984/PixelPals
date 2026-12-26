package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class CorgiBonePlayTest {
    private val left = SignatureSpot.find(emptyList())
    private val right = left.copy(x = 1000f - left.x)
    private val full = SignatureSpot(894f, 746f, 108f)

    @Test fun sniffGripOfferAndReleaseAreOrderedAndAllPosesHaveJawLandmarks() {
        for (stage in PetStage.entries) for (spot in listOf(left, right, full)) {
            for (rhythm in SignatureRhythm.entries + null) {
                val visit = SignatureVisit(PetType.CORGI, stage, spot, rhythm,
                    FurnitureMemory(3, CompanionEmotion.EXCITED))
                val bone = requireNotNull(visit.bone)
                val motion = CompanionMotion()
                val web = TelaHomeWeb()
                visit.start(motion, web)
                val holds = mutableListOf<Boolean>()
                val skills = mutableSetOf<Int>()
                var sniffs = false
                var returned = false
                var shown = false
                var tug = false
                var previous = 0f
                for (tick in 0..2000) {
                    visit.advance(.02f, motion, web, 1f, 290f)
                    if (visit.phase == SignatureVisit.Phase.DONE) break
                    if (visit.phase != SignatureVisit.Phase.ACTION) {
                        assertFalse(bone.held)
                        assertEquals(0f, visit.offsetX, .001f)
                        continue
                    }
                    val frame = bone.frame
                    val jaw = bone.jaw(frame)
                    assertTrue(jaw.x in 0f..255f && jaw.y in 0f..255f)
                    if (stage == PetStage.ADULT) assertNotEquals(2, frame)
                    if (holds.lastOrNull() != bone.held) {
                        if (holds.isNotEmpty()) assertEquals(CorgiBonePlay.NOSE, frame)
                        holds += bone.held
                    }
                    if (!bone.held && frame == CorgiBonePlay.NOSE) sniffs = true
                    if (bone.held) assertTrue(sniffs)
                    val progress = visit.offsetX * spot.direction
                    assertTrue(progress >= -.01f && abs(previous - progress) < 14f)
                    assertTrue(motion.y + visit.floorOffset in 430f..749f)
                    previous = progress
                    if (frame in 10..13) {
                        assertTrue(bone.held)
                        skills += frame
                        assertEquals(if (shown) spot.direction > 0 else spot.direction < 0, bone.facingLeft)
                        if (shown) returned = true
                    }
                    if (bone.offering) {
                        assertTrue(bone.held && progress > 80f)
                        assertEquals(22, frame)
                        assertFalse(bone.answer(0f, 0f))
                        if (!shown) assertTrue(bone.answer(bone.mouthX, bone.mouthY))
                        shown = true
                        if (bone.tug > .5f) tug = true
                    }
                }
                assertEquals(listOf(false, true, false), holds)
                assertEquals(setOf(10, 11, 12, 13), skills)
                assertTrue("$stage $spot $rhythm", returned && tug && bone.answered)
                assertEquals(SignatureVisit.Phase.DONE, visit.phase)
                assertEquals(0f, visit.floorOffset, .01f)
                assertEquals(500f, motion.x, .1f)
                assertEquals(650f, motion.y, .1f)
            }
        }
    }

    @Test fun ignoringAnOfferDoesNotTrapTheDogOrScheduleAnotherRound() {
        for (stage in PetStage.entries) {
            val visit = SignatureVisit(PetType.CORGI, stage, left)
            val bone = requireNotNull(visit.bone)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            visit.start(motion, web)
            var offered = false
            repeat(500) {
                visit.advance(.1f, motion, web, .86f, 290f)
                if (bone.offering) offered = true
            }
            assertTrue(offered && !bone.answered && !bone.held)
            assertFalse(bone.answer(bone.mouthX, bone.mouthY))
            assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        }
    }
}
