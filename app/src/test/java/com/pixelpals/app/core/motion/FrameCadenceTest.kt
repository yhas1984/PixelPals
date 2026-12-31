package com.pixelpals.app.core.motion

import org.junit.Assert.*
import org.junit.Test

class FrameCadenceTest {
    @Test fun flightAndWalkingUseTheSameFractionOfTheirOwnCruiseSpeed() {
        for (tempo in listOf(.7f, .95f)) {
            assertTrue(FrameCadence.calmTravel(0f, tempo, true))
            assertTrue(FrameCadence.calmTravel(60f * tempo, tempo, true))
            assertFalse(FrameCadence.calmTravel(85f * tempo, tempo, true))
            assertTrue(FrameCadence.calmTravel(85f * tempo, tempo, false))
            assertFalse(FrameCadence.calmTravel(161f, tempo, false))
        }
    }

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

    @Test fun oneMissedPulseDoesNotShiftEveryRemainingEffectFrame() {
        val first = 1_000_000_000L
        val pulse = 1_000_000_000L / 120
        val late = first + 5 * pulse
        val phase = FrameCadence.ambientAnchor(first, late)
        assertFalse(FrameCadence.due(33, phase, late + 2 * pulse))
        assertTrue(FrameCadence.due(33, phase, first + 8 * pulse))
        assertEquals(first + 1_000_000_000L / 30, phase)
        // A stall must never cause a burst of queued redraws.
        for (missed in listOf(2L, 3L, 10L, 60L)) {
            val now = first + (4 + missed) * pulse
            assertEquals(now, FrameCadence.ambientAnchor(first, now))
        }
    }

    @Test fun alignedEffectsKeepThirtyFramesAtCommonRefreshRates() {
        for (hz in listOf(60, 90, 120)) {
            var anchor = 0L
            val frames = mutableListOf<Int>()
            repeat(hz * 4) { pulse ->
                val now = 1_000_000_000L + pulse * 1_000_000_000L / hz
                if (FrameCadence.due(FrameCadence.AMBIENT, anchor, now)) {
                    frames.add(pulse)
                    anchor = FrameCadence.ambientAnchor(anchor, now)
                }
            }
            assertEquals((0 until hz * 4 step (hz / 30)).toList(), frames)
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

    @Test fun briefWebPausesKeepWingsMovingWithoutChangingSleepHuntsOrPatrols() {
        fun interval(sleep: Long = 0L, active: Boolean = false, settled: Boolean = true): Long =
            FrameCadence.homeInterval(sleep, active, calm = true, restingOnWeb = settled, animateWebPause = true)
        assertEquals(66L, interval())
        assertEquals(83L, interval(sleep = 80L))
        assertEquals(FrameCadence.ACTIVE, interval(active = true))
        assertEquals(FrameCadence.AMBIENT, interval(settled = false))
        for (hz: Int in listOf(60, 90, 120)) {
            var last: Long = 0L
            var draws: Int = 0
            repeat(hz) { pulse ->
                val now: Long = 1_000_000_000L + pulse * 1_000_000_000L / hz
                if (FrameCadence.due(interval(), last, now)) {
                    draws++
                    last = now
                }
            }
            assertEquals(15, draws)
        }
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
