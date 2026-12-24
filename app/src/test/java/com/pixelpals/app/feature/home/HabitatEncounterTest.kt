package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class HabitatEncounterTest {
    @Test fun anApproachPrecedesThePoseAndBothEaseOutBeforeResuming() {
        for (pet in PetType.entries) for (stage in PetStage.entries) {
            val cue = HabitatEncounter(pet, stage)
            cue.elapse(12f)
            cue.begin(568f, 600f, 200f, true)
            assertTrue(cue.active)
            assertEquals(-1f, cue.side, 0f)
            assertEquals(0f, cue.approach, 0f)
            var seen = false
            var peak = 0f
            repeat(80) {
                cue.advance(.05f)
                if (cue.progress in .09f.. .15f) {
                    seen = true
                    assertTrue(cue.approach > 0f && cue.attention == 0f)
                }
                assertTrue((cue.clip != null) xor (cue.frame != null))
                peak = maxOf(peak, cue.beat)
            }
            assertTrue("$pet $stage", seen && peak > .98f)
            assertFalse(cue.active)
            assertFalse(cue.ready)
            assertEquals(0f, cue.lift, 0f)
            assertEquals(0f, cue.approach, 0f)
            assertEquals(0f, cue.tilt, .001f)
        }
    }

    @Test fun babiesNoticeSoonerAndTakeMoreTime() {
        for (pet in PetType.entries) {
            val baby = HabitatEncounter(pet, PetStage.BABY)
            val adult = HabitatEncounter(pet, PetStage.ADULT)
            baby.elapse(9f)
            adult.elapse(9f)
            assertTrue(baby.ready)
            assertFalse(adult.ready)
            adult.elapse(3f)
            for (cue in listOf(baby, adult)) {
                cue.begin(500f, 650f, 180f, false)
                cue.advance(5f)
                assertTrue(cue.progress in .03f.. .06f)
            }
            assertTrue(baby.progress < adult.progress)
        }
    }

    @Test fun cancellationRequiresAnotherQuietInterval() {
        val cue = HabitatEncounter(PetType.MOKI, PetStage.ADULT)
        cue.elapse(12f)
        cue.begin(500f, 650f, 180f, false)
        cue.begin(340f, 520f, 100f, true)
        assertEquals(500f, cue.x, 0f)
        assertEquals(1, cue.index)
        cue.cancel()
        cue.elapse(30f)
        cue.begin(340f, 520f, 100f, true)
        assertFalse(cue.active)
        cue.elapse(14f)
        cue.begin(340f, 520f, 100f, true)
        assertTrue(cue.active)
        assertEquals(0, cue.index)
    }
}
