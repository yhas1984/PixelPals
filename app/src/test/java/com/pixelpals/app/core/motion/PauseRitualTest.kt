package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class PauseRitualTest {
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)

    @Test fun eachAgeHasItsOwnTimingAndReturnsToTheSameSupport() {
        for (pet in pets) {
            val baby = PauseRitual(pet, PetStage.BABY)
            val adult = PauseRitual(pet, PetStage.ADULT)
            assertFalse(baby.poses.contentEquals(adult.poses))
            assertTrue(baby.duration > adult.duration)
            for (ritual in listOf(baby, adult)) {
                assertEquals(0, ritual.poses.first())
                assertEquals(0, ritual.poses.last())
                for (frame in ritual.poses) assertTrue(frame in 0..3 ||
                    pet == PetType.TELA && frame == 33 || pet == PetType.YUKI && frame in 8..11)
                assertEquals(0f, ritual.lean(1f), .001f)
                when (pet) {
                    PetType.YUKI -> assertEquals(.12f, ritual.headY(.69f), .001f)
                    PetType.MENTA -> assertEquals(1f, ritual.bloom(.69f), .001f)
                    PetType.TELA -> assertEquals(5f, ritual.stitches(.69f), .001f)
                    else -> fail()
                }
            }
        }
    }

    @Test fun aRitualWaitsForAQuietStopAndOnlyGreetsAfterAnUninterruptedFinish() {
        for (pet in pets) for (stage in PetStage.entries) {
            var claims = 0
            var live = false
            var emotion: PauseAccent? = null
            val routine = PauseRoutine(pet, stage, requireNotNull(InstinctClock.create(pet, SeededPetRandom(7))),
                canTellStory = { live }, claimRitual = { claims++; true }) { emotion }
            fun next(energy: Int) {
                repeat(570) { routine.advance(.1f, true, false, energy) }
                assertTrue(routine.advance(.1f, true, true, energy))
            }
            next(90)
            live = true
            next(59)
            for (kind in PauseAccent.Kind.entries) {
                emotion = PauseAccent(kind, .9f)
                next(90)
                assertEquals(emotion, routine.gesture?.accent)
            }
            assertEquals(0, claims)
            emotion = null
            next(60)
            assertEquals(1, claims)
            assertNotNull(routine.gesture?.ritual)
            assertFalse(routine.advance(.1f, true, true, 59))
            assertNull(routine.gesture)
            next(80)
            live = false
            assertFalse(routine.advance(.1f, true, true, 80))
            assertNull(routine.gesture)
            live = true
            next(80)
            repeat(50) { routine.advance(.1f, true, true, 80) }
            assertEquals(PauseAccent.Kind.NESTLE, routine.gesture?.accent?.kind)
            repeat(30) { routine.advance(.1f, true, true, 80) }
            assertNull(routine.gesture)
            assertEquals(3, claims)
        }
    }
}
