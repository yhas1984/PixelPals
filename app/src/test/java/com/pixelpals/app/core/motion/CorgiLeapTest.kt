package com.pixelpals.app.core.motion

import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CorgiFetchMotion
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CorgiLeapTest {
    @Test fun startsAndLandsOnPlantedPaws() {
        for (stage in PetStage.entries) {
            val leap = CorgiLeap(stage)
            assertEquals(6, leap.frame(0f))
            assertEquals(6, leap.frame(leap.duration))
            assertEquals(0f, leap.travel(.54f), 0f)
            assertEquals(1f, leap.travel(leap.duration), 0f)
            assertEquals(0f, leap.lift(leap.duration), 0f)
            assertEquals((0..6).toSet(), (0..1600 step 40).map { leap.frame(it * .001f) }.toSet())
        }
    }

    @Test fun puppyHasShorterFlightAndLowerApex() {
        val puppy = CorgiLeap(PetStage.BABY)
        val adult = CorgiLeap(PetStage.ADULT)
        assertTrue(puppy.reach < adult.reach && puppy.flight < adult.flight)
        for (leap in listOf(puppy, adult)) {
            val midpoint = .55f + leap.flight / 2f
            assertEquals(3, leap.frame(midpoint))
            assertEquals(if (leap === puppy) .26f else .345f, leap.lift(midpoint), .0001f)
            assertEquals(leap.lift(midpoint - .1f), leap.lift(midpoint + .1f), .0001f)
        }
    }

    @Test fun fetchRadiusIsSpecificToTheUniform() {
        for (stage in PetStage.entries) for (dressed in listOf(false, true)) {
            val plan = CorgiFetchMotion.createPlan(CarePoint(300f, 900f), PetBounds(0, 960, 100, 900),
                240, false, false, stage, 204f, firefighter = dressed)
            val radius = plan.bodySize * if (dressed) .076f else .10f
            assertEquals(1104f - radius, CorgiFetchMotion.getPose(plan, 0).ballY, .01f)
        }
    }
}
