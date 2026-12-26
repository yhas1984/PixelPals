package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class CorgiPickupTest {
    @Test fun preservesGrabPointAndReturnsToTheSameFloorWithoutSliding() {
        for (stage in PetStage.entries) for (hz in listOf(20, 60, 120)) {
            val motion = CompanionMotion()
            motion.finishExcursion(false, 500f, 600f)
            val size = if (stage == PetStage.BABY) 150f else 220f
            val dog = CorgiPickup(stage, size, motion)
            dog.start(450f, 535f, 0)
            dog.move(550f, 335f, 120)
            repeat(hz / 4) { assertTrue(dog.advance(1f / hz)) }
            assertEquals(600f, dog.x, .01f)
            assertEquals(600f, dog.ground, .01f)
            var previous = dog.elevation()
            dog.release()
            assertEquals(previous, dog.elevation(), .001f)
            dog.move(200f, 300f, 500)
            repeat(hz) {
                val active = dog.advance(1f / hz)
                assertTrue(dog.elevation() in 0f..previous)
                assertEquals(600f, dog.x, .001f)
                previous = dog.elevation()
                if (!active) assertEquals(0f, previous, 0f)
            }
            assertFalse(dog.advance(.01f))
            assertEquals(0f, dog.carry.suspension, .001f)
        }
    }

    @Test fun catchingDuringDescentKeepsTheCurrentPositionAndResetsTheDropClock() {
        val motion = CompanionMotion()
        motion.finishExcursion(false, 500f, 600f)
        val dog = CorgiPickup(PetStage.BABY, 170f, motion)
        dog.start(500f, 530f, 0)
        dog.move(620f, 300f, 150)
        dog.advance(.05f)
        dog.release()
        dog.advance(.17f)
        val before = dog.elevation()
        dog.start(630f, 300f, 400)
        dog.move(630f, 300f, 415)
        assertEquals(620f, dog.x, .01f)
        assertEquals(before, dog.elevation(), .01f)
        dog.release()
        dog.advance(.01f)
        assertEquals(before, dog.elevation(), 1f)
    }

    @Test fun immediateReleaseAndOffscreenTravelStayInTheRoom() {
        val motion = CompanionMotion()
        motion.finishExcursion(false, 500f, 600f)
        val dog = CorgiPickup(PetStage.ADULT, 220f, motion)
        dog.start(500f, 500f, 0)
        dog.move(2000f, -3000f, 100)
        assertEquals(890f, dog.x, .01f)
        assertTrue(dog.elevation() <= 380f)
        dog.move(-400f, 3000f, 200)
        assertEquals(110f, dog.x, .01f)
        dog.release()
        repeat(30) { dog.advance(.02f) }
        assertFalse(dog.advance(.01f))
        assertEquals(0f, dog.elevation(), 0f)
    }
}
