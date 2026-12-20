package com.pixelpals.app.feature.care

import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.feature.home.GingerYarnPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GingerYarnDesktopPlanTest {
    // PetBounds.right is the rightmost logical window x, not the sprite's right edge.
    private val bounds = PetBounds(left = 0, right = 840, top = 150, floor = 1900)

    @Test fun centeredPetStartsWithItsBallOnTheChosenSide() {
        val right = GingerYarnDesktopPlan.create(CarePoint(400f, 1600f), bounds, 240, facingLeft = false)
        assertEquals(400f, right.startWindowX, .01f)
        assertEquals(1600f, right.startWindowY, .01f)
        assertEquals(500f, right.startWorldX, .01f)
        assertEquals(600f, right.ballStartWorldX, .01f)
        assertEquals(
            100f * right.scale,
            right.centerX(right.ballStartWorldX) - right.centerX(right.startWorldX),
            .01f,
        )
        val left = GingerYarnDesktopPlan.create(CarePoint(400f, 1600f), bounds, 240, facingLeft = true)
        assertEquals(400f, left.ballStartWorldX, .01f)
        assertTrue(right.ballBaseCenterY > 1600f)
        assertTrue(right.ballCenterY(40f) < right.ballCenterY(0f))
    }

    @Test fun ballStartStaysCloseAndOnScreenAtEveryEdge() {
        val ballHalf: Float = 240f * .40f / 2f
        for (startX in listOf(0f, 120f, 400f, 720f, 840f)) {
            for (facingLeft in listOf(false, true)) {
                val plan = GingerYarnDesktopPlan.create(CarePoint(startX, 1600f), bounds, 240, facingLeft)
                val petCenter: Float = plan.centerX(plan.startWorldX)
                val ballCenter: Float = plan.centerX(plan.ballStartWorldX)
                assertTrue(
                    "ball stays within one 100-unit offset (start=$startX, facingLeft=$facingLeft)",
                    abs(ballCenter - petCenter) <= 100f * plan.scale + .05f,
                )
                assertTrue("ball left edge stays on screen", ballCenter - ballHalf >= -0.05f)
                assertTrue("ball right edge stays on screen", ballCenter + ballHalf <= 1080f + 0.05f)
                val windowX: Float = plan.petWindowX(plan.startWorldX)
                assertTrue("pet starts inside the travel bounds", windowX >= bounds.left - .05f && windowX <= bounds.right + .05f)
            }
        }
    }

    @Test fun wholeRoutineFieldStaysInsideTheTravelBounds() {
        val plan = GingerYarnDesktopPlan.create(CarePoint(400f, 1600f), bounds, 240, facingLeft = false)
        val leftWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MIN_X)
        val rightWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MAX_X)
        assertTrue("left field edge is reachable", leftWindow >= bounds.left - .05f)
        assertTrue("right field edge is reachable", rightWindow <= bounds.right + .05f)
        assertTrue("the whole field fits horizontally", rightWindow - leftWindow >= 0f)
        assertEquals(
            plan.startWindowY,
            plan.petWindowY(GingerYarnPlay.FLOOR_Y),
            .01f,
        )
        assertEquals(
            plan.startWindowY - 88f * plan.scale,
            plan.petWindowY(GingerYarnPlay.FLOOR_Y - 88f),
            .01f,
        )
    }

    @Test fun narrowBoundsShrinkTheFieldInsteadOfClippingIt() {
        val narrow = PetBounds(left = 0, right = 120, top = 120, floor = 800)
        val plan = GingerYarnDesktopPlan.create(CarePoint(0f, 500f), narrow, 240, facingLeft = false)
        val leftWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MIN_X)
        val rightWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MAX_X)
        assertTrue(plan.scale <= narrow.width / 800f + .0001f)
        assertTrue(leftWindow >= narrow.left - .05f)
        assertTrue(rightWindow <= narrow.right + .05f)
        assertTrue(rightWindow >= leftWindow)
    }
}
