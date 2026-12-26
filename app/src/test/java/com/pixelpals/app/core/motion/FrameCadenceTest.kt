package com.pixelpals.app.core.motion

import org.junit.Assert.*
import org.junit.Test

class FrameCadenceTest {
    @Test fun noDoubleDrawOnFastDisplays() {
        for (hz in listOf(60, 90, 120)) {
            var last = 0L
            var count = 0
            for (frame in 0 until hz) {
                val now = 1_000_000_000L + frame * 1_000_000_000L / hz
                if (FrameCadence.due(FrameCadence.AMBIENT, last, now)) {
                    count++
                    last = now
                }
            }
            assertEquals(30, count)
        }
    }

    @Test fun inputCanWakeQuietFramesAndLateUpdatesNeverSleepAgain() {
        val start = 2_000_000_000L
        assertTrue(FrameCadence.due(0, start, start + 8_333_333L))
        assertFalse(FrameCadence.due(16, start, start + 8_333_333L))
        assertTrue(FrameCadence.due(16, start, start + 16_666_666L))
        assertEquals(0L, FrameCadence.delayMs(33, start, start + 35_000_000L))
        assertEquals(19L, FrameCadence.delayMs(33, start, start + 5_000_000L))
    }

    @Test fun contactAndFastActionOverrideCalmDrawing() {
        assertEquals(83L, FrameCadence.homeInterval(0, interacting = false, calm = true, restingOnWeb = true))
        assertEquals(16L, FrameCadence.homeInterval(0, interacting = true, calm = true, restingOnWeb = true))
        assertEquals(16L, FrameCadence.homeInterval(80, interacting = true, calm = true))
        assertEquals(16L, FrameCadence.homeInterval(0, interacting = false, calm = false))
        assertEquals(33L, FrameCadence.homeInterval(0, interacting = false, calm = true))
        assertEquals(33L, FrameCadence.homeInterval(25, interacting = false, calm = true))
        assertEquals(83L, FrameCadence.homeInterval(80, interacting = false, calm = true))
    }
}
