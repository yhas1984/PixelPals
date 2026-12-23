package com.pixelpals.app.core.rest

import com.pixelpals.app.core.motion.MokiMode
import com.pixelpals.app.core.motion.MokiMotionController
import com.pixelpals.app.core.motion.MokiSurface
import org.junit.Assert.*
import org.junit.Test

class MokiRestTest {
    @Test fun slowingDownForSleepDoesNotCycleTheFeetInPlace() {
        for (scale in listOf(.72f, 1f)) {
            val actor = MokiMotionController(1f, growth = scale)
            actor.updateViewport(1200, 1800, 160f)
            for (tick in 1..600) {
                if (actor.update(1f / 60).mode == MokiMode.CRAWL) break
            }
            val start = actor.getPose().x
            actor.requestRest(true)
            var moving = 0
            repeat(60) {
                val pose = actor.update(1f / 60)
                if (pose.mode == MokiMode.CRAWL) {
                    assertEquals(4 + ((pose.x - start) / (92f * .15f * scale)).toInt() % 4, pose.frameIndex)
                    moving++
                }
            }
            assertTrue(moving > 30 && actor.readyForRest)
        }
    }

    @Test fun restRequestFromEverySurfaceReachesBottomPerchAndHolds() {
        for (surface: MokiSurface in MokiSurface.entries) {
            val controller: MokiMotionController = MokiMotionController(1f)
            controller.updateViewport(400, 800, 100f)
            var found: Boolean = false
            for (tick: Int in 0 until 100_000) {
                controller.update(1f / 60f)
                if (controller.surface == surface && controller.mode == MokiMode.CRAWL) {
                    found = true
                    break
                }
            }
            assertTrue("Reach $surface", found)
            val previousMode: MokiMode = controller.mode
            controller.requestRest(true)
            assertEquals("Request preserves current action", previousMode, controller.mode)
            var ready: Boolean = false
            for (tick: Int in 0 until 100_000) {
                controller.update(1f / 60f)
                if (controller.readyForRest) { ready = true; break }
            }
            assertTrue("Rest from $surface", ready)
            assertEquals(MokiSurface.BOTTOM, controller.surface)
            val position = controller.getPose()
            repeat(600) { controller.update(1f / 60f) }
            assertTrue(controller.readyForRest)
            assertEquals(position.x, controller.getPose().x, 0f)
            assertEquals(position.y, controller.getPose().y, 0f)
            assertEquals(0f, controller.getPose().rotationDegrees, 0f)
            controller.requestRest(false)
            repeat(150) { controller.update(1f / 60f) }
            assertFalse(controller.readyForRest)
        }
    }
}
