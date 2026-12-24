package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class SignatureVisitTest {
    private val guests = PetType.entries.filterNot { it == PetType.GINGER }

    @Test fun roomsHaveDistinctActionsAndReserveExistingPlacements() {
        assertEquals(12, PetType.entries.map(SignatureSpot::action).distinct().size)
        val items = mutableListOf<HomeDecorationEntity>()
        for (row in 0..2) for (column in listOf(0, 4)) {
            val spot = SignatureSpot.find(items)
            assertTrue(kotlin.math.abs(HomeGrid.centerX(column) - spot.x) < 30f)
            assertTrue(spot.contains(spot.x, spot.floor - .45f * spot.width))
            assertFalse(spot.contains(500f, 600f))
            items += HomeDecorationEntity("corgi", "shelf-$row-$column", column, row)
        }
        val fallback = SignatureSpot.find(items)
        assertTrue(fallback.x + fallback.width / 2 <= 1000f && fallback.floor <= 760f)
    }

    @Test fun everyRouteReleasesTheActorAtItsStartingPoint() {
        val places = listOf(SignatureSpot.find(emptyList()), SignatureSpot(837.5f, 462.5f, 202f),
            SignatureSpot(137.5f, 668.5f, 134f), SignatureSpot(894f, 746f, 108f))
        for (pet in guests) for (stage in PetStage.entries) for (spot in places) {
            val visit = SignatureVisit(pet, stage, spot)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            val label = "$pet $stage $spot"
            val phases = mutableSetOf<SignatureVisit.Phase>()
            visit.start(motion, web)
            for (step in 0..850) {
                phases.add(visit.phase)
                assertTrue(label, visit.contact in 0f..1f && visit.progress in 0f..1f)
                assertTrue(label, visit.objectX in 65f..930f)
                if (visit.phase == SignatureVisit.Phase.DONE) break
                if (visit.phase == SignatureVisit.Phase.ACTION) {
                    assertTrue(label, visit.pose.active)
                    assertEquals(label, 1f, visit.contact, 0f)
                }
                visit.advance(.04f, motion, web, .86f, 210f)
            }
            assertEquals(label, SignatureVisit.Phase.entries.toSet(), phases)
            assertEquals(label, 500f, motion.x, .1f)
            assertEquals(label, 650f, motion.y, .1f)
            assertEquals(label, 0, web.currentNodeIndex)
            assertEquals(label, 0f, visit.lift, .01f)
            assertEquals(label, 0f, visit.offsetX, .01f)
            assertFalse(label, visit.pose.active)
        }
    }

    @Test fun corgiUsesTheCleanChaseFramesForTheDiscAtBothAges() {
        for (stage in PetStage.entries) {
            val cue = SignatureVisit(PetType.CORGI, stage, SignatureSpot.find(emptyList())).pose
            cue.beginContact(300f, 450f, 200f, true)
            val frames = mutableSetOf<Int>()
            while (cue.active) {
                frames += requireNotNull(cue.frame)
                cue.advance(.03f)
            }
            assertEquals(setOf(0, 2), frames)
        }
    }

    @Test fun theSledAndRiderShareOneDisplacementAtEveryStep() {
        for (stage in PetStage.entries) {
            val spot = SignatureSpot.find(emptyList())
            val visit = SignatureVisit(PetType.YUKI, stage, spot)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            var peak = 0f
            visit.start(motion, web)
            repeat(450) {
                visit.advance(.05f, motion, web, 1f, 200f)
                if (visit.phase == SignatureVisit.Phase.ACTION) {
                    assertEquals(visit.objectX, motion.x + visit.offsetX, .1f)
                    peak = maxOf(peak, visit.ride)
                }
            }
            assertEquals(if (stage == PetStage.BABY) 189f else 285f, peak, .3f)
        }
    }
}
