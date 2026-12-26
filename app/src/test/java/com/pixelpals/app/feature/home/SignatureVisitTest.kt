package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class SignatureVisitTest {
    private val guests = PetType.entries.filterNot { it == PetType.GINGER }

    @Test fun taroLeavesSpaceUnderTheSpoutWithoutDisplacingOtherFurniture() {
        val left = SignatureSpot.find(emptyList(), PetType.TARO)
        val occupied = listOf(HomeDecorationEntity("taro", "shelf", 0, 0))
        val right = SignatureSpot.find(occupied, PetType.TARO)
        assertEquals(1000f - left.x, right.x, .01f)
        assertTrue(left.x - left.width * .71f > 175f)
        assertTrue(left.contains(left.x, left.floor - .4f * left.width))
        val crowded = occupied + HomeDecorationEntity("taro", "ball", 3, 0)
        assertEquals(SignatureSpot.find(crowded), SignatureSpot.find(crowded, PetType.TARO))
        val centre = listOf(HomeDecorationEntity("taro", "ball", 2, 1))
        assertEquals(SignatureSpot.find(centre), SignatureSpot.find(centre, PetType.TARO))
    }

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

    @Test fun theRiderStaysOnTheRotatingSeatUntilDismountAndTheEmptySledReturns() {
        for (stage in PetStage.entries) {
            val spot = SignatureSpot.find(emptyList())
            val visit = SignatureVisit(PetType.YUKI, stage, spot)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            val sled = requireNotNull(visit.sled)
            var peak = 0f
            var riderOff = false
            visit.start(motion, web)
            repeat(450) {
                visit.advance(.05f, motion, web, 1f, 200f)
                if (sled.passenger) {
                    assertEquals(sled.seatX, motion.x + visit.offsetX, .1f)
                    peak = maxOf(peak, visit.objectX)
                }
                if (sled.active && sled.slide > .5f) {
                    assertTrue(motion.x + visit.offsetX - visit.objectX > 300f)
                    riderOff = true
                }
            }
            assertTrue(riderOff)
            assertEquals(if (stage == PetStage.BABY) 682f else 715f, peak, .3f)
            assertEquals(spot.x, visit.objectX, .01f)
        }
    }
}
