package com.pixelpals.app.feature.home

import org.junit.Assert.*
import org.junit.Test

class GingerTreeVisitTest {
    @Test fun everyJumpPreparesOnItsSupportBeforeShowingTheAirPose() {
        for (fps: Int in listOf(30, 60, 120)) {
            val visit: GingerTreeVisit = GingerTreeVisit(500f, 650f)
            val preparationTimes: MutableMap<String, Float> = mutableMapOf()
            repeat(fps * 35) {
                val phase: String = visit.phase.name
                val expected: Pair<Float, Float>? = when (visit.phase) {
                    GingerTreeVisit.Phase.COIL -> GingerCatTree.TAKEOFF_X to GingerCatTree.FLOOR_Y
                    GingerTreeVisit.Phase.COIL_LOW -> GingerCatTree.LOW_X to GingerCatTree.LOW_Y
                    GingerTreeVisit.Phase.COIL_MID -> GingerCatTree.MID_X to GingerCatTree.MID_Y
                    GingerTreeVisit.Phase.COIL_TOP -> GingerCatTree.TOP_X to GingerCatTree.TOP_Y
                    else -> null
                }
                if (expected != null) {
                    assertEquals(expected.first, visit.x, .001f)
                    assertEquals(expected.second, visit.y, .001f)
                    assertEquals("pounce", visit.clip)
                    assertEquals(0f, visit.clipSeconds, .001f)
                    preparationTimes[phase] = (preparationTimes[phase] ?: 0f) + 1f / fps
                }
                if (visit.isAirborne) {
                    assertEquals("pounce", visit.clip)
                    assertTrue(visit.clipSeconds >= .12f)
                }
                visit.advance(1f / fps)
            }
            assertEquals(setOf("COIL", "COIL_LOW", "COIL_MID", "COIL_TOP"), preparationTimes.keys)
            preparationTimes.values.forEach { assertTrue(it in .34f..(.35f + 1f / fps + .001f)) }
            assertEquals(GingerTreeVisit.Phase.DONE, visit.phase)
        }
    }

    @Test fun climbsEveryPlatformAndReturnsWithoutChangingItsOrigin() {
        for (start in listOf(180f to 445f, 500f to 650f, 830f to 651f)) {
            val visit = GingerTreeVisit(start.first, start.second)
            val phases = mutableSetOf<GingerTreeVisit.Phase>()
            repeat(8000) {
                visit.advance(1f / 60f)
                phases.add(visit.phase)
                assertTrue("x out of bounds at ${visit.phase}: ${visit.x}", visit.x in 100f..860f)
                assertTrue("y out of bounds at ${visit.phase}: ${visit.y}", visit.y in 280f..680f)
                when (visit.phase) {
                    GingerTreeVisit.Phase.LAND_LOW -> {
                        assertEquals(GingerCatTree.LOW_X, visit.x, .001f); assertEquals(GingerCatTree.LOW_Y, visit.y, .001f)
                    }
                    GingerTreeVisit.Phase.LAND_MID -> {
                        assertEquals(GingerCatTree.MID_X, visit.x, .001f); assertEquals(GingerCatTree.MID_Y, visit.y, .001f)
                    }
                    GingerTreeVisit.Phase.LAND_TOP, GingerTreeVisit.Phase.PERCH -> {
                        assertEquals(GingerCatTree.TOP_X, visit.x, .001f); assertEquals(GingerCatTree.TOP_Y, visit.y, .001f)
                    }
                    else -> Unit
                }
            }
            assertEquals(GingerTreeVisit.Phase.entries.toSet(), phases)
            assertEquals(start.first, visit.x, .001f)
            assertEquals(start.second, visit.y, .001f)
            assertEquals(start.first < GingerCatTree.TAKEOFF_X, visit.facingLeft)
            assertEquals(GingerTreeVisit.Phase.DONE, visit.phase)
            val motion: CompanionMotion = CompanionMotion()
            motion.finishExcursion(visit.facingLeft)
            assertEquals(visit.facingLeft, motion.isFacingLeft)
            assertEquals(visit.facingLeft, motion.turnFromFacingLeft)
            assertFalse(motion.isTurning)
            assertEquals(CompanionActivity.OBSERVE, motion.activity)
            assertEquals(0f, motion.speed, .001f)
        }
    }
}