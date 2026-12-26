package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class LumiTreePlayTest {
    @Test fun bothSidesAndAllRhythmsLightUpAtContactAndReleaseWithoutInput() {
        val places = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 463f, 202f),
            SignatureSpot(164f, 615f, 134f), SignatureSpot(894f, 746f, 108f))
        for (stage in PetStage.entries) for (spot in places) for (rhythm in SignatureRhythm.entries) {
            val reach = if (stage == PetStage.BABY) LumiReach(40f, 74f) else LumiReach(68f, 142f)
            val visit = SignatureVisit(PetType.LUMI, stage, spot, rhythm, lumiReach = reach)
            val tree = requireNotNull(visit.tree)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            visit.start(motion, web)
            var contacts = 0
            var offers = 0
            for (step in 0..1100) {
                visit.advance(.033f, motion, web, 1f, tree.size)
                if (visit.phase == SignatureVisit.Phase.DONE) break
                if (tree.touching) {
                    assertEquals(38, tree.frame)
                    assertEquals(0f, visit.lift, 0f)
                    assertEquals(1f, tree.reach, .001f)
                    assertEquals(spot.direction > 0, tree.mirrored)
                    assertEquals(tree.tipX, motion.x + visit.offsetX - spot.direction * reach.side, .1f)
                    assertEquals(tree.tipY, motion.y + visit.floorOffset - reach.height, .1f)
                    contacts++
                }
                if (contacts == 0) assertEquals(0f, tree.light, 0f)
                if (tree.starSize > 0f) {
                    assertTrue(contacts > 0)
                    assertTrue(tree.starX in 56f..944f && tree.starY in 56f..704f)
                }
                if (tree.offering) {
                    assertTrue(tree.contains(tree.starX, tree.starY))
                    assertFalse(tree.contains(tree.starX + 80f, tree.starY))
                    offers++
                } else assertFalse(tree.catchStar())
            }
            assertTrue(contacts > 8 && offers > 35)
            assertEquals(SignatureVisit.Phase.DONE, visit.phase)
            assertFalse(tree.answered)
            assertEquals(0f, tree.starSize, 0f)
            assertEquals(0f, tree.lift, 0f)
            assertEquals(0f, visit.offsetX, 0f)
            assertEquals(500f, motion.x, .1f)
            assertEquals(650f, motion.y, .1f)
        }
    }

    @Test fun evenLateTapsReachTheMovingPawOnceAndSettleBeforeReturning() {
        for (stage in PetStage.entries) for (whenTapped in listOf(4.23f, 5.3f, 6.35f)) {
            val visit = SignatureVisit(PetType.LUMI, stage, SignatureSpot.find(emptyList()))
            val tree = requireNotNull(visit.tree)
            visit.pose.beginContact(500f, 510f, tree.size, true)
            while (tree.seconds < whenTapped) visit.pose.advance(.004f)
            val x = tree.starX
            val y = tree.starY
            assertTrue(tree.catchStar())
            assertFalse(tree.catchStar())
            assertEquals(x, tree.starX, .01f)
            assertEquals(y, tree.starY, .01f)
            while (tree.seconds < whenTapped + .38f) visit.pose.advance(.004f)
            tree.locatePaw(440f, 301f - tree.lift)
            assertTrue(tree.lift > 0f)
            assertEquals(26, tree.frame)
            assertEquals(tree.pawX, tree.starX, .01f)
            assertEquals(tree.pawY, tree.starY, .01f)
            while (visit.pose.active) visit.pose.advance(.02f)
            assertFalse(tree.offering)
            assertEquals(0f, tree.starSize, 0f)
            assertEquals(0f, tree.lift, 0f)
            assertEquals(0, tree.frame)
        }
    }
}
