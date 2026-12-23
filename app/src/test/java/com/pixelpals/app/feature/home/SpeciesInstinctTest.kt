package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.DuckHop
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class SpeciesInstinctTest {
    private val wheel = HomeDecorationEntity("taro", "pinwheel", 4, 0)
    private fun clock(pet: PetType) = requireNotNull(InstinctClock.create(pet, SeededPetRandom(4)))

    @Test fun onlyReviewedPetsJoinAndTimeAwayCannotQueueAnAction() {
        for (pet in PetType.entries) {
            val continuing = pet in listOf(PetType.MOKI, PetType.TARO, PetType.PATITO,
                PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
            val pausing = pet in listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
            assertEquals(continuing || pausing, InstinctClock.supportsRituals(pet))
            assertEquals(continuing || pausing, InstinctClock.supportsContinuity(pet))
            assertEquals(continuing || pausing,
                InstinctClock.create(pet, SeededPetRandom(4)) != null)
        }
        val timer = clock(PetType.MOKI)
        repeat(150) { timer.due(.1f, true) }
        assertTrue(timer.due(.1f, true))
        assertFalse(timer.due(500f, false))
        repeat(40) { assertFalse(timer.due(.1f, true)) }
        timer.started()
        repeat(300) { assertFalse(timer.due(.1f, true)) }
    }

    @Test fun hiddenFlightHostsDeferReadyGesturesWithoutShorteningLongerWaits(): Unit {
        for (pet in listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)) {
            val timer: InstinctClock = clock(pet)
            repeat(150) { timer.due(.1f, true) }
            assertTrue(timer.due(0f, true))
            repeat(2) { timer.onHostHidden() }
            repeat(49) { assertFalse(timer.due(.1f, true)) }
            timer.due(.1f, true)
            assertTrue(timer.due(.1f, true))
            timer.started()
            timer.onHostHidden()
            repeat(310) { assertFalse(timer.due(.1f, true)) }
        }
    }

    @Test fun insectWaitsForContactAndHatchlingLooksLonger() {
        val baby = MokiHunt(PetStage.BABY)
        val adult = MokiHunt(PetStage.ADULT)
        repeat(10) { baby.advance(.1f); adult.advance(.1f) }
        assertEquals(13, baby.frame)
        assertTrue(baby.insectVisible)
        assertEquals(14, adult.frame)
        assertFalse(adult.insectVisible)
        repeat(4) { baby.advance(.1f) }
        assertEquals(14, baby.frame)
        assertFalse(baby.insectVisible)
    }

    @Test fun hopStaysInsideBothEdgesAndAlwaysLands() {
        for (start in listOf(140f, 860f)) for (stage in PetStage.entries) {
            val hop = DuckHop(start, 140f, 860f, 200f, stage, start == 140f, 30f)
            val frames = mutableSetOf<Int>()
            repeat(120) {
                hop.advance(.016f)
                frames.add(hop.frame)
                assertTrue(hop.lift in 0f..30f)
                assertTrue(hop.x in 140f..860f)
            }
            assertEquals(setOf(8, 4, 9, 6, 7), frames)
            assertEquals(0f, hop.lift, .01f)
            assertEquals(8, hop.frame)
            assertEquals(if (stage == PetStage.BABY) 210f else 284f, kotlin.math.abs(hop.x - start), .01f)
        }
    }

    @Test fun slowTaroCompletesTheTripWithoutATimeout() {
        val motion = CompanionMotion()
        motion.finishExcursion(true, 145f, 675f)
        val action = HomeInstinct(PetType.TARO, PetStage.BABY, motion, clock(PetType.TARO))
        var watching = 0
        var started = false
        for (tick in 1..900) {
            action.advance(.1f, true, listOf(wheel), .31f)
            if (action.active) started = true
            if (action.watching) {
                assertEquals(HomeGrid.centerX(wheel.column) - 164f, motion.x, .1f)
                assertFalse(motion.isFacingLeft)
                watching++
            }
            if (started && !action.active) break
        }
        assertTrue(watching >= 14)
        assertFalse(action.active)
        assertEquals(145f, motion.x, .01f)
        assertEquals(675f, motion.y, .01f)
    }

    @Test fun removingAPinwheelOrStartingCareReleasesTheActorWhereItIs() {
        for (pet in listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)) {
            val motion = CompanionMotion()
            motion.finishExcursion(false)
            val action = HomeInstinct(pet, PetStage.ADULT, motion, clock(pet))
            for (tick in 1..160) {
                action.advance(.1f, true, listOf(wheel), 1f)
                if (action.active) break
            }
            assertTrue(action.active)
            repeat(6) { action.advance(.1f, true, listOf(wheel), 1f) }
            val x = action.hop?.x ?: motion.x
            assertFalse(action.advance(.1f, pet == PetType.TARO, emptyList(), 1f))
            assertFalse(action.active)
            assertEquals(x, motion.x, .01f)
            assertEquals(CompanionActivity.OBSERVE, motion.activity)
        }
    }
}
