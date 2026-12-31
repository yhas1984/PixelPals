package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.AtlasOutfit

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class TelaLoomPlayTest {
    private val rooms: List<SignatureSpot> = listOf(SignatureSpot.find(emptyList()), SignatureSpot(836f, 462.5f, 202f),
        SignatureSpot(164f, 565.5f, 134f), SignatureSpot(836f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))

    @Test fun threadEndsMeetAndBothSidesMirrorTheSamePattern() {
        for (r: Float in listOf(118f, 155f)) {
            val left: SilkHeart = SilkHeart(r)
            val right: SilkHeart = SilkHeart(-r)
            assertEquals(left.x(0f), left.x(1f), .001f)
            assertEquals(left.y(0f), left.y(1f), .001f)
            for (i: Int in 0..96) {
                val t: Float = i / 96f
                assertEquals(1000f, left.x(t) + right.x(t), .01f)
                assertEquals(left.y(t), right.y(t), .01f)
                assertTrue(left.x(t) in 345f..655f && left.y(t) in 240f..540f)
            }
        }
    }

    @Test fun twoBabyBouncesOrOneAdultFlipReturnToTheOriginalNode() {
        for (stage: PetStage in PetStage.entries) for (spot: SignatureSpot in rooms)
            for (outfit in listOf(null, AtlasOutfit.SEAMSTRESS, AtlasOutfit.CLOCKMAKER)) for (at: Float in listOf(6.51f, 9.07f))
                exercise(SignatureVisit(PetType.TELA, stage, spot, SignatureRhythm.LIVELY,
                    FurnitureMemory(4, CompanionEmotion.EXCITED), loomOutfit = outfit), stage, at)
    }

    @Test fun weaveAndRewindWithoutInputAtEveryPace() {
        for (stage: PetStage in PetStage.entries) for (spot: SignatureSpot in rooms)
            for (rhythm: SignatureRhythm in SignatureRhythm.entries)
                exercise(SignatureVisit(PetType.TELA, stage, spot, rhythm), stage, null)
    }

    private fun exercise(visit: SignatureVisit, stage: PetStage, at: Float?) {
        val loom: TelaLoomPlay = requireNotNull(visit.loom)
        val web: TelaHomeWeb = TelaHomeWeb()
        val motion: CompanionMotion = CompanionMotion()
        val size: Float = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.TELA, stage)
        repeat(150) { web.advance(.04f, inspectNode = 4) }
        assertEquals(4, web.currentNodeIndex)
        visit.start(motion, web)
        var lastX: Float? = null
        var lastY: Float = 0f
        var stitched: Float = 0f
        var offered: Boolean = false
        var airborne: Boolean = false
        var launches: Int = 0
        var rotation: Float = 0f
        val poses: MutableSet<Int> = mutableSetOf()
        for (step: Int in 0..3600) {
            visit.advance(.015f, motion, web, .87f, size)
            if (visit.phase == SignatureVisit.Phase.DONE) break
            if (!loom.playing) continue
            assertEquals(loom.anchor, web.currentNodeIndex)
            assertTrue(loom.x in 72f..928f && loom.feet in 130f..730f)
            if (lastX != null) assertTrue("discontinuity at ${loom.seconds}", hypot(loom.x - lastX, loom.feet - lastY) < 29f)
            lastX = loom.x
            lastY = loom.feet
            if (!loom.active) continue
            if (loom.seconds == 0f) {
                assertEquals(loom.shuttleX, loom.x, .01f)
                assertEquals(loom.shuttleY, loom.feet, .01f)
            }
            assertTrue(loom.stitch >= stitched)
            stitched = loom.stitch
            poses.add(loom.frame)
            if (stitched == 1f && !loom.answered) {
                assertEquals(0f, loom.roll, .001f)
                assertEquals(0f, loom.lift, 0f)
                assertEquals(0f, loom.spring, 0f)
            }
            if (stitched > 0f) {
                val y: Float = loom.heart.y(stitched)
                assertEquals(loom.heart.x(stitched), loom.x, .01f)
                assertEquals(y + if (loom.lift > 0f) -loom.lift else loom.deflection(loom.x, y), loom.feet, .01f)
            }
            for (point: WebPoint in web.flies) {
                assertEquals(0f, loom.deflection(point.x, point.y), .01f)
                if (point.x == 500f) assertTrue(loom.flyY(point) < 0f)
                else assertEquals(point.y, loom.flyY(point), .01f)
            }
            if (loom.offering) {
                offered = true
                assertEquals(1f, stitched, 0f)
                assertNotNull(visit.invitationLabel)
                assertFalse(visit.answerAt(575f, loom.jewelY))
                if (at != null && loom.seconds >= at) {
                    assertTrue(visit.answerAt(500f, loom.jewelY))
                    assertTrue(visit.busyAt(500f, loom.jewelY))
                    assertFalse(visit.answerInvitation())
                }
            } else assertNull(visit.invitationLabel)
            if (!airborne && loom.lift > 0f) launches++
            airborne = loom.lift > 0f
            rotation = maxOf(rotation, abs(loom.roll))
        }
        assertTrue(offered && poses.size >= 9)
        assertEquals(if (at == null) 0 else if (visit.baby) 2 else 1, launches)
        assertEquals(at != null && !visit.baby, rotation > 359f)
        assertEquals(SignatureVisit.Phase.DONE, visit.phase)
        assertFalse(visit.pose.active || loom.playing || loom.offering)
        assertEquals(4, web.currentNodeIndex)
        assertTrue(web.atRestingNode && web.flies.indices.all(web::isFlyVisible))
        assertTrue(web.hunt(2))
    }
}
