package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class RoomDiscoveryTest {
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private fun item(id: String, x: Int, y: Int = 1, pet: PetType = PetType.CORGI) =
        HomeDecorationEntity(pet.name.lowercase(), id, x, y)

    @Test fun everySlotIsReachableAndThePetTurnsBeforeInspection() {
        for (stage in PetStage.entries) for (cat in listOf(false, true)) {
            for (x in 0..4) for (y in 0..2) {
                val target = item("fern", x, y)
                val visit = RoomDiscovery.beside(target, listOf(target), 500f, stage)
                assertTrue(visit.fraction in 0f..1f)
                assertTrue(visit.floorY in 430f..680f)
                assertTrue(abs(visit.standX - HomeGrid.centerX(x)) >= 160f)
                val motion = CompanionMotion(gingerPostures = cat)
                motion.inspect(visit)
                for (tick in 0..450) {
                    motion.advance(.05f, 0f, 0f, 1f, 50)
                    if (motion.activity == CompanionActivity.OBSERVE && !motion.isTurning &&
                        motion.gingerPostureTransition == null) break
                }
                assertEquals(CompanionActivity.OBSERVE, motion.activity)
                assertEquals(visit.standX, motion.x, .1f)
                assertEquals(visit.floorY, motion.y, .1f)
                assertEquals(visit.facesLeft, motion.isFacingLeft)
                assertTrue(motion.gingerIsSeated)
            }
        }
    }

    @Test fun usesAnUnoccupiedSideEvenWhenFartherAway() {
        val target = item("lantern", 2)
        val visit = RoomDiscovery.beside(target, listOf(target, item("fern", 1)), 300f, PetStage.ADULT)
        assertTrue(visit.facesLeft)
        assertTrue(visit.standX > 650f)
    }

    @Test fun onlyOwnValidItemsAreVisitedAndAlternativesRotate() {
        val invalid = listOf(item("fern", 5), item("missing", 2), item("ball", 1, pet = PetType.LUMI), item("oak_shelf", 0))
        assertNull(RoomDiscovery.choose(PetType.CORGI, invalid, null, null, false, .6f))
        val fern = item("fern", 3)
        assertEquals(fern, RoomDiscovery.choose(PetType.CORGI, invalid + fern + item("ball", 0), "ball", "ball", true, .99f))
        assertFalse(RoomDiscovery.accepts(PetType.TARO, item("ball", 1, pet = PetType.TARO)))
    }

    @Test fun speciesAndTimeChangeWhichDecorationWins() {
        for ((i, pet) in pets.withIndex()) {
            val choices = listOf("ceramic_bowl", "ball", "lantern").mapIndexed { x, id -> item(id, x, pet = pet) }
            fun visits(night: Boolean) = (0..119).map { RoomDiscovery.choose(pet, choices, null, null, night, it / 120f) }
            val daytime = visits(false)
            assertTrue(daytime.count { it == choices[i] } > 60)
            assertTrue(visits(true).count { it == choices[2] } > daytime.count { it == choices[2] })
        }
    }

    @Test fun explorationRequiresVisibleTimeAndCancelsWhenCareWins() {
        for (pet in pets) {
            val daily = DailyRoutine(pet, PetStage.BABY, SeededPetRandom(12))
            daily.hasSurroundings = true
            repeat(120) { daily.advance(.1f, true, 80, LearnedPersonality.initial) }
            assertEquals(RoutineStep.WALK, daily.next(.5f, null))
            assertTrue(daily.discovering)
            assertEquals(RoutineStep.INSPECT, daily.next(.5f, null))
            daily.advance(.1f, true, 80, LearnedPersonality.initial)
            assertTrue(daily.inspectionTime > 0f)
            daily.advance(.1f, false, 80, LearnedPersonality.initial)
            assertFalse(daily.discovering)
            assertEquals(0f, daily.inspectionTime, 0f)
            daily.requestDiscovery()
            daily.advance(.1f, true, 20, LearnedPersonality.initial)
            assertFalse(daily.busy)
        }
    }
}
