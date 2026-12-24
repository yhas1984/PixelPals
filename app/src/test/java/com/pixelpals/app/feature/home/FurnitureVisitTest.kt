package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class FurnitureVisitTest {
    @Test fun bedAndShelvesAreReachableInEverySlotAtBothAges() {
        for (pet in PetType.entries) for (stage in PetStage.entries)
            for (row in 0 until HomeGrid.ROWS) for (column in 0 until HomeGrid.COLUMNS)
                for (id in listOf("linen_bed", "oak_shelf")) {
                    val item = HomeDecorationEntity(pet.name.lowercase(), id, column, row)
                    assertTrue(FurnitureVisit.accepts(item, pet))
                    val visit = FurnitureVisit(item, pet, stage, true)
                    val motion = CompanionMotion(gingerPostures = pet == PetType.GINGER)
                    val web = TelaHomeWeb()
                    val label = "$pet $stage $id ($column,$row)"
                    visit.start(motion, listOf(item))
                    val seen = mutableSetOf<FurnitureVisit.Phase>()
                    var frames = 0
                    while (visit.phase != FurnitureVisit.Phase.DONE && frames++ < 500) {
                        visit.advance(.05f, motion, web, 1f, 210f)
                        assertTrue(label, visit.contact in 0f..1f)
                        if (!seen.add(visit.phase)) continue
                        if (visit.phase == FurnitureVisit.Phase.NAP || visit.phase == FurnitureVisit.Phase.PEEK) {
                            assertEquals(label, 1f, visit.contact, 0f)
                            if (pet == PetType.TELA) {
                                assertTrue(label, web.atRestingNode)
                                assertEquals(label, TelaHomeWeb.nodeAbove(visit.center, HomeGrid.centerY(row)), web.currentNodeIndex)
                            } else if (visit.bed) {
                                assertEquals(label, visit.center.coerceAtLeast(140f), motion.x, .1f)
                                assertEquals(label, visit.ground, motion.y, .1f)
                            }
                            if (visit.bed) assertEquals(label, CompanionActivity.REST, motion.activity)
                            else assertTrue(label, visit.pose.active)
                        }
                    }
                    assertEquals(label, FurnitureVisit.Phase.DONE, visit.phase)
                    assertTrue(label, (if (visit.bed) FurnitureVisit.Phase.WAKE else FurnitureVisit.Phase.PEEK) in seen)
                    assertEquals(label, 0f, visit.contact, 0f)
                    assertNotEquals(label, CompanionActivity.REST, motion.activity)
                }
    }

    @Test fun invitationsNeverSelectMissingForeignOrMisplacedObjects() {
        val bed = HomeDecorationEntity("corgi", "linen_bed", 0, 0)
        val shelf = HomeDecorationEntity("corgi", "oak_shelf", 2, 1)
        val invalid = listOf(bed.copy(petId = "ginger"), shelf.copy(column = 5), bed.copy(decorationId = "ball"))
        fun choose(items: List<HomeDecorationEntity>, previous: String? = null, energy: Int = 75) =
            FurnitureVisit.choose(items + invalid, PetType.CORGI, shelf.decorationId, previous, energy)
        assertNull(choose(emptyList()))
        assertEquals(shelf, choose(listOf(bed, shelf)))
        assertEquals(bed, choose(listOf(bed, shelf), shelf.decorationId))
        assertEquals(bed, choose(listOf(bed, shelf), energy = 50))
        assertEquals(bed, choose(listOf(bed)))
    }

    @Test fun gingerTouchesThePendantOnlyAfterLandingAndTheKittenTakesLonger() {
        fun climb(stage: PetStage): Pair<Int, Float> {
            val visit = GingerTreeVisit(730f, 615f, stage, 465f)
            var peak = 0f
            var ticks = 0
            var landed = false
            while (visit.phase != GingerTreeVisit.Phase.DONE && ticks++ < 1500) {
                visit.advance(.02f)
                if (visit.phase == GingerTreeVisit.Phase.LAND_MID) landed = true
                if (!landed) assertEquals(0f, visit.pompomDegrees, 0f)
                peak = maxOf(peak, abs(visit.pompomDegrees))
            }
            assertEquals(GingerTreeVisit.Phase.DONE, visit.phase)
            assertEquals(730f, visit.x, .01f)
            assertEquals(615f, visit.y, .01f)
            assertEquals(0f, visit.pompomDegrees, .02f)
            return ticks to peak
        }
        val baby = climb(PetStage.BABY)
        val adult = climb(PetStage.ADULT)
        assertTrue(baby.first > adult.first)
        assertTrue(baby.second > 10f && baby.second < adult.second)
    }
}
