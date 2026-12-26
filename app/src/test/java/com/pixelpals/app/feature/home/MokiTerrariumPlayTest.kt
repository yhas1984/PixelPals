package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class MokiTerrariumPlayTest {
    private val rooms = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(894f, 746f, 108f))

    @Test fun climbingUsesFourHoldsAndReleasesWithoutATap() {
        for (stage in PetStage.entries) for (spot in rooms) for (rhythm in SignatureRhythm.entries) {
            val visit = SignatureVisit(PetType.MOKI, stage, spot, rhythm)
            val play = requireNotNull(visit.terrarium)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            val holds = linkedSetOf<Int>()
            var offered = false
            var camouflaged = false
            var previousX = 0f
            var previousY = 0f
            val frames = mutableSetOf<Int>()
            visit.start(motion, web)
            for (step in 0..1100) {
                visit.advance(.033f, motion, web, 1f, play.size)
                if (visit.phase == SignatureVisit.Phase.DONE) break
                if (!visit.pose.active) continue
                val x = motion.x + visit.offsetX
                val y = motion.y + visit.floorOffset - visit.lift
                if (frames.isNotEmpty()) {
                    assertTrue(kotlin.math.abs(x - previousX) < 33f)
                    assertTrue(kotlin.math.abs(y - previousY) < 33f)
                }
                frames.add(play.frame)
                if (play.camouflage > .95f) {
                    camouflaged = true
                    assertEquals(0, play.frame)
                }
                previousX = x
                previousY = y
                if (play.gripping) {
                    holds.add(play.grip)
                    assertEquals(spot.direction > 0, play.mirrored)
                }
                if (play.perched) {
                    assertEquals(play.perchY, y - .04f * play.size, .01f)
                }
                if (play.offering) {
                    offered = true
                    assertNotNull(visit.invitationLabel)
                    assertTrue(visit.invitationContains(play.insectX, play.insectY))
                    assertFalse(visit.invitationContains(play.insectX + 80f, play.insectY))
                    assertTrue(play.insectX in 68f..932f && play.insectY in 68f..692f)
                } else assertFalse(visit.answerInvitation())
            }
            assertEquals(listOf(0, 1, 2, 3), holds.toList())
            assertTrue(offered && camouflaged && frames.containsAll(listOf(18, 19)))
            assertTrue(frames.none { it in 13..16 })
            assertEquals(SignatureVisit.Phase.DONE, visit.phase)
            assertFalse(play.answered)
            assertEquals(0f, play.bugAlpha, 0f)
            assertEquals(0f, play.branch, 0f)
            assertEquals(0f, visit.lift, .01f)
            assertEquals(0f, visit.offsetX, .01f)
            assertEquals(500f, motion.x, .1f)
            assertEquals(650f, motion.y, .1f)
        }
    }

    @Test fun aSingleStrikeTracksTheTipEvenOnTheLastTap() {
        for (stage in PetStage.entries) for (spot in rooms) for (time in listOf(3.1f, 4.13f, 5.38f)) {
            val pads = List(4) { MokiLandmark(58f, 32f + it * 20f) }
            val reach = MokiReach(pads, MokiLandmark(103f, 40f), MokiLandmark(79f, 44f))
            val visit = SignatureVisit(PetType.MOKI, stage, spot, mokiReach = reach)
            val play = requireNotNull(visit.terrarium)
            visit.pose.beginContact(500f, 510f, play.size, true)
            while (play.seconds < time) visit.pose.advance(.004f)
            val x = play.insectX
            val y = play.insectY
            assertTrue(visit.answerInvitation())
            assertEquals(x, play.insectX, .01f)
            assertEquals(y, play.insectY, .01f)
            val poses = linkedSetOf<Int>()
            while (visit.pose.active) {
                assertNull(visit.invitationLabel)
                assertFalse(visit.answerInvitation())
                if (play.frame in 13..16) poses.add(play.frame)
                if (play.striking) {
                    val point = if (play.frame == 14) reach.tongue else reach.curl
                    val centre = spot.x + spot.direction * play.standDistance + visit.offsetX
                    assertEquals(centre + spot.direction * point.side, play.insectX, .01f)
                    assertEquals(play.perchY - point.height, play.insectY, .01f)
                    assertEquals(spot.direction < 0, play.mirrored)
                }
                visit.pose.advance(.005f)
            }
            assertEquals(listOf(13, 14, 15, 16), poses.toList())
            assertEquals(0f, play.bugAlpha, 0f)
        }
    }
}
