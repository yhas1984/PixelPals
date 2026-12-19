package com.pixelpals.app.core.evolution

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvolutionTimelineTest {

    @Test
    fun adultStartsAtReveal() {
        assertFalse(EvolutionTimeline.isAdult(EvolutionTimeline.REVEAL_MS - 1))
        assertTrue(EvolutionTimeline.isAdult(EvolutionTimeline.REVEAL_MS))
    }

    @Test
    fun flashPeaksAtRevealAndDisappearsOutsideWindow() {
        assertEquals(0.86f, EvolutionTimeline.flashAlpha(EvolutionTimeline.REVEAL_MS), 0.0001f)
        assertEquals(0f, EvolutionTimeline.flashAlpha(0L), 0f)
        assertEquals(
            0f,
            EvolutionTimeline.flashAlpha(
                EvolutionTimeline.REVEAL_MS + EvolutionTimeline.FLASH_HALF_WINDOW_MS,
            ),
            0f,
        )
        assertTrue(
            EvolutionTimeline.flashAlpha(EvolutionTimeline.REVEAL_MS - 100L) >
                EvolutionTimeline.flashAlpha(EvolutionTimeline.REVEAL_MS - 160L),
        )
        assertTrue(
            EvolutionTimeline.flashAlpha(EvolutionTimeline.REVEAL_MS + 100L) >
                EvolutionTimeline.flashAlpha(EvolutionTimeline.REVEAL_MS + 160L),
        )
    }

    @Test
    fun titleFadesInOnlyAfterReveal() {
        assertEquals(0f, EvolutionTimeline.titleAlpha(EvolutionTimeline.TITLE_START_MS - 1), 0f)
        assertEquals(
            1f,
            EvolutionTimeline.titleAlpha(EvolutionTimeline.TITLE_START_MS + EvolutionTimeline.TITLE_FADE_MS),
            0f,
        )
        assertTrue(EvolutionTimeline.titleAlpha(EvolutionTimeline.TITLE_START_MS) == 0f)
    }

    @Test
    fun chargeProgressIsClampedToRevealWindow() {
        assertEquals(0f, EvolutionTimeline.chargeProgress(0L), 0f)
        assertEquals(0f, EvolutionTimeline.chargeProgress(EvolutionTimeline.CHARGE_START_MS), 0f)
        assertEquals(1f, EvolutionTimeline.chargeProgress(EvolutionTimeline.REVEAL_MS), 0f)
    }

    @Test
    fun chargePulseMarksThreeBeatsBetweenStartAndReveal() {
        assertEquals(0f, EvolutionTimeline.chargePulse(EvolutionTimeline.CHARGE_START_MS), 0f)
        assertEquals(0f, EvolutionTimeline.chargePulse(EvolutionTimeline.REVEAL_MS), 0f)
        val midpoint: Long = (EvolutionTimeline.CHARGE_START_MS + EvolutionTimeline.REVEAL_MS) / 2L
        assertEquals(1f, EvolutionTimeline.chargePulse(midpoint), 0.0001f)
        val firstBeat: Long = EvolutionTimeline.CHARGE_START_MS +
            (EvolutionTimeline.REVEAL_MS - EvolutionTimeline.CHARGE_START_MS) / 6L
        assertTrue(EvolutionTimeline.chargePulse(firstBeat) > 0.9f)
        assertTrue(EvolutionTimeline.chargePulse(midpoint - 200L) > 0f)
    }

    @Test
    fun celebrationFadesInAfterReveal() {
        assertEquals(
            0f,
            EvolutionTimeline.celebrationProgress(EvolutionTimeline.CELEBRATION_START_MS - 1),
            0f,
        )
        assertEquals(
            1f,
            EvolutionTimeline.celebrationProgress(
                EvolutionTimeline.CELEBRATION_START_MS + EvolutionTimeline.CELEBRATION_FADE_MS,
            ),
            0f,
        )
        assertTrue(EvolutionTimeline.celebrationProgress(EvolutionTimeline.CELEBRATION_START_MS + 350L) > 0f)
        assertTrue(EvolutionTimeline.CELEBRATION_START_MS > EvolutionTimeline.TITLE_START_MS)
    }

    @Test
    fun elapsedAndCompletionClampAtDuration() {
        assertEquals(EvolutionTimeline.DURATION_MS, EvolutionTimeline.elapsed(Long.MAX_VALUE))
        assertEquals(0L, EvolutionTimeline.elapsed(-100L))
        assertFalse(EvolutionTimeline.isComplete(EvolutionTimeline.DURATION_MS - 1))
        assertTrue(EvolutionTimeline.isComplete(EvolutionTimeline.DURATION_MS))
    }

    @Test
    fun reducedMotionUsesAShorterTimeline() {
        assertEquals(9600L, EvolutionTimeline.DURATION_MS)
        assertEquals(2600L, EvolutionTimeline.REDUCED_DURATION_MS)
        assertEquals(EvolutionTimeline.DURATION_MS, EvolutionTimeline.durationMs(false))
        assertEquals(EvolutionTimeline.REDUCED_DURATION_MS, EvolutionTimeline.durationMs(true))
        assertEquals(EvolutionTimeline.REDUCED_DURATION_MS, EvolutionTimeline.reducedElapsed(Long.MAX_VALUE))
        assertEquals(0L, EvolutionTimeline.reducedElapsed(-10L))
        assertFalse(EvolutionTimeline.reducedIsComplete(EvolutionTimeline.REDUCED_DURATION_MS - 1))
        assertTrue(EvolutionTimeline.reducedIsComplete(EvolutionTimeline.REDUCED_DURATION_MS))
    }

    @Test
    fun reducedMotionCrossfadesToAdultThenShowsTitleAndBadge() {
        assertEquals(0f, EvolutionTimeline.reducedFadeInAlpha(0L), 0f)
        assertEquals(1f, EvolutionTimeline.reducedFadeInAlpha(EvolutionTimeline.REDUCED_FADE_IN_MS), 0f)
        assertEquals(0f, EvolutionTimeline.reducedAdultBlend(0L), 0f)
        assertEquals(0f, EvolutionTimeline.reducedAdultBlend(EvolutionTimeline.REDUCED_CROSSFADE_START_MS), 0f)
        assertEquals(
            1f,
            EvolutionTimeline.reducedAdultBlend(
                EvolutionTimeline.REDUCED_CROSSFADE_START_MS + EvolutionTimeline.REDUCED_CROSSFADE_MS,
            ),
            0f,
        )
        assertTrue(EvolutionTimeline.reducedAdultBlend(EvolutionTimeline.REDUCED_DURATION_MS / 2L) > 0f)
        assertEquals(0f, EvolutionTimeline.reducedTitleAlpha(EvolutionTimeline.REDUCED_TITLE_START_MS - 1), 0f)
        assertEquals(0f, EvolutionTimeline.reducedBadgeAlpha(EvolutionTimeline.REDUCED_BADGE_START_MS - 1), 0f)
    }

    @Test
    fun reducedMotionStagesStayWithinTheReducedDuration() {
        val end: Long = EvolutionTimeline.REDUCED_DURATION_MS
        assertTrue(EvolutionTimeline.REDUCED_FADE_IN_MS < EvolutionTimeline.REDUCED_CROSSFADE_START_MS)
        assertTrue(EvolutionTimeline.REDUCED_CROSSFADE_START_MS + EvolutionTimeline.REDUCED_CROSSFADE_MS < end)
        assertTrue(EvolutionTimeline.REDUCED_TITLE_START_MS + EvolutionTimeline.REDUCED_TITLE_FADE_MS < end)
        assertTrue(EvolutionTimeline.REDUCED_BADGE_START_MS + EvolutionTimeline.REDUCED_BADGE_FADE_MS < end)
        assertTrue(EvolutionTimeline.REDUCED_CROSSFADE_START_MS < EvolutionTimeline.REDUCED_TITLE_START_MS)
        assertTrue(EvolutionTimeline.REDUCED_TITLE_START_MS < EvolutionTimeline.REDUCED_BADGE_START_MS)
    }

    @Test
    fun finalFrameIsFullyAdultAndFullyLabelledInBothTimelines() {
        assertTrue(EvolutionTimeline.isAdult(EvolutionTimeline.DURATION_MS))
        assertEquals(1f, EvolutionTimeline.titleAlpha(EvolutionTimeline.DURATION_MS), 0f)
        assertEquals(1f, EvolutionTimeline.celebrationProgress(EvolutionTimeline.DURATION_MS), 0f)
        assertEquals(1f, EvolutionTimeline.reducedAdultBlend(EvolutionTimeline.REDUCED_DURATION_MS), 0f)
        assertEquals(1f, EvolutionTimeline.reducedTitleAlpha(EvolutionTimeline.REDUCED_DURATION_MS), 0f)
        assertEquals(1f, EvolutionTimeline.reducedBadgeAlpha(EvolutionTimeline.REDUCED_DURATION_MS), 0f)
    }
}
