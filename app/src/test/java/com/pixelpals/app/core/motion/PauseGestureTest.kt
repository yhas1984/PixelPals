package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class PauseGestureTest {
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private fun routine(pet: PetType, stage: PetStage) =
        PauseRoutine(pet, stage, requireNotNull(InstinctClock.create(pet, SeededPetRandom(19))))

    @Test fun stageAndEnergyChangeTheGestureWithoutUsingTravelHeatOrSleepFrames() {
        for (pet in pets) {
            val sequences = mutableSetOf<List<Int>>()
            for (stage in PetStage.entries) for (gentle in listOf(false, true)) {
                val gesture = PauseGesture(pet, stage, gentle)
                val frames = mutableListOf<Int>()
                val safe = when (pet) {
                    PetType.YUKI -> setOf(0, 1, 2, 3, 8, 9, 10, 11)
                    PetType.TELA -> setOf(0, 1, 2, 3, 33)
                    else -> setOf(0, 1, 2, 3)
                }
                do {
                    assertTrue(gesture.frame in safe)
                    if (frames.lastOrNull() != gesture.frame) frames.add(gesture.frame)
                } while (gesture.advance(.016f))
                assertEquals(0, frames.first())
                assertEquals(0, frames.last())
                assertEquals(0f, gesture.tilt, .001f)
                assertTrue("$pet $stage $gentle", sequences.add(frames))
            }
        }
    }

    @Test fun travelWaitsForAStopAndInterruptionsDoNotCountAsCompletedGestures() {
        for (pet in pets) for (stage in PetStage.entries) {
            val routine = routine(pet, stage)
            repeat(170) { assertFalse(routine.advance(.1f, true, false, 85)) }
            assertTrue(routine.waiting)
            routine.cancel()
            repeat(49) { assertFalse(routine.advance(.1f, true, true, 85)) }
            repeat(3) { routine.advance(.1f, true, true, 85) }
            assertFalse(requireNotNull(routine.gesture).gentle)
            assertFalse(routine.advance(.1f, false, true, 85))
            assertNull(routine.gesture)
            repeat(580) { routine.advance(.1f, true, false, 85) }
            assertTrue(routine.advance(.1f, true, true, 85))
            assertFalse(requireNotNull(routine.gesture).gentle)
            repeat(40) { routine.advance(.1f, true, true, 85) }
            assertNull(routine.gesture)
            repeat(580) { routine.advance(.1f, true, false, 85) }
            assertTrue(routine.advance(.1f, true, true, 85))
            assertTrue(requireNotNull(routine.gesture).gentle)
        }
    }

    @Test fun lowEnergyAndLossOfFootingBlockInitiative() {
        for (pet in pets) for (stage in PetStage.entries) {
            val routine = routine(pet, stage)
            repeat(180) { assertFalse(routine.advance(.1f, true, true, 44)) }
            repeat(160) { routine.advance(.1f, true, false, 45) }
            assertTrue(routine.advance(.1f, true, true, 45))
            assertTrue(requireNotNull(routine.gesture).gentle)
            assertFalse(routine.advance(.1f, true, false, 45))
            assertNull(routine.gesture)
        }
    }
}
