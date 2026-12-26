package com.pixelpals.app.feature.care

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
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
    private val baselineInWindow = 235f

    @Test fun rollsKeepSpaceForBothAgesToLandAndReverseAtTheEdges() {
        for (stage in PetStage.entries) for (x in 0..840 step 60) for (seed in 0..19) {
            val plan = GingerYarnDesktopPlan.create(CarePoint(x.toFloat(), 1600f), bounds, 240,
                seed % 2 == 0, baselineInWindow, stage)
            val play = plan.play(stage, kotlin.random.Random(seed))
            var ticks = 0
            while (play.phase != GingerYarnPlay.Phase.DONE) {
                assertTrue(++ticks < 1200)
                play.advance(1f / 60)
                if (!play.isAirborne) {
                    val gap = abs(play.x - play.ballX)
                    val minimum = when (play.phase) {
                        GingerYarnPlay.Phase.LAND_HIT, GingerYarnPlay.Phase.CHASE -> 126f
                        else -> GingerYarnPlay.BALL_SIDE_OFFSET
                    }
                    assertTrue("$stage x=$x seed=$seed phase=${play.phase} gap=$gap", gap >= minimum - .01f)
                }
            }
        }
    }

    @Test fun kittenKeepsHerWindowWhileTheYarnMovesCloser() {
        val plan = GingerYarnDesktopPlan.create(CarePoint(400f, 1600f), bounds, 240, false, 135f, PetStage.BABY)
        val body = 240 * PetArtworkScale.growthScale(PetType.GINGER, PetStage.BABY)
        assertEquals(400f, plan.petWindowX(plan.startWorldX), .01f)
        assertEquals(520f + GingerYarnPlay.BALL_SIDE_OFFSET * body / GingerYarnPlay.PET_HEIGHT,
            plan.centerX(plan.ballStartWorldX), .01f)
        assertEquals(1735f - body * GingerYarnPlay.BALL_SIDE_HEIGHT, plan.ballBaseCenterY, .01f)
    }

    @Test fun centeredPetStartsWithItsBallAtItsSide() {
        val right = GingerYarnDesktopPlan.create(
            CarePoint(400f, 1600f), bounds, 240, facingLeft = false, baselineInWindow,
        )
        assertEquals(400f, right.startWindowX, .01f)
        assertEquals(1600f, right.startWindowY, .01f)
        assertEquals(500f, right.startWorldX, .01f)
        assertEquals(670f, right.ballStartWorldX, .01f)
        assertEquals(
            GingerYarnPlay.BALL_SIDE_OFFSET * right.scale,
            right.centerX(right.ballStartWorldX) - right.centerX(right.startWorldX),
            .05f,
        )
        assertEquals(
            1600f + baselineInWindow - 240f * GingerYarnPlay.BALL_SIDE_HEIGHT,
            right.ballBaseCenterY,
            .01f,
        )
        assertTrue("ball sits beside her body, above her feet", right.ballBaseCenterY < 1600f + baselineInWindow)
        assertTrue("ball sits below her head", right.ballBaseCenterY > 1600f + baselineInWindow - 240f)
        val left = GingerYarnDesktopPlan.create(
            CarePoint(400f, 1600f), bounds, 240, facingLeft = true, baselineInWindow,
        )
        assertEquals(330f, left.ballStartWorldX, .01f)
        assertTrue(right.ballCenterY(40f) < right.ballCenterY(0f))
    }

    @Test fun ballStartStaysCloseAndOnScreenAtEveryEdge() {
        val ballHalf: Float = 240f * .40f / 2f
        for (startX in listOf(0f, 120f, 400f, 720f, 840f)) {
            for (facingLeft in listOf(false, true)) {
                val plan = GingerYarnDesktopPlan.create(
                    CarePoint(startX, 1600f), bounds, 240, facingLeft, baselineInWindow,
                )
                val petCenter: Float = plan.centerX(plan.startWorldX)
                val ballCenter: Float = plan.centerX(plan.ballStartWorldX)
                assertTrue(
                    "ball stays at her side (start=$startX, facingLeft=$facingLeft)",
                    abs(ballCenter - petCenter) <= GingerYarnPlay.BALL_SIDE_OFFSET * plan.scale + .05f,
                )
                assertTrue("ball left edge stays on screen", ballCenter - ballHalf >= -0.05f)
                assertTrue("ball right edge stays on screen", ballCenter + ballHalf <= 1080f + 0.05f)
                val windowX: Float = plan.petWindowX(plan.startWorldX)
                assertTrue("pet starts inside the travel bounds", windowX >= bounds.left - .05f && windowX <= bounds.right + .05f)
            }
        }
    }

    @Test fun wholeRoutineFieldStaysInsideTheTravelBounds() {
        val plan = GingerYarnDesktopPlan.create(
            CarePoint(400f, 1600f), bounds, 240, facingLeft = false, baselineInWindow,
        )
        val leftWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MIN_X)
        val rightWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MAX_X)
        assertTrue("left field edge is reachable", leftWindow >= bounds.left - .05f)
        assertTrue("right field edge is reachable", rightWindow <= bounds.right + .05f)
        assertTrue("the whole field fits horizontally", rightWindow - leftWindow >= 0f)
        assertEquals(plan.startWindowY, plan.petWindowY(GingerYarnPlay.FLOOR_Y), .01f)
        assertEquals(
            plan.startWindowY - 88f * plan.scale,
            plan.petWindowY(GingerYarnPlay.FLOOR_Y - 88f),
            .01f,
        )
    }

    @Test fun narrowBoundsShrinkTheFieldInsteadOfClippingIt() {
        val narrow = PetBounds(left = 0, right = 120, top = 120, floor = 800)
        val plan = GingerYarnDesktopPlan.create(
            CarePoint(0f, 500f), narrow, 240, facingLeft = false, petBaselineInWindow = 200f,
        )
        val leftWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MIN_X)
        val rightWindow: Float = plan.petWindowX(GingerYarnPlay.WORLD_MAX_X)
        assertTrue(plan.scale <= narrow.width / 800f + .0001f)
        assertTrue(leftWindow >= narrow.left - .05f)
        assertTrue(rightWindow <= narrow.right + .05f)
        assertTrue(rightWindow >= leftWindow)
    }
}
