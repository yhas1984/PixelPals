package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingCarouselPolicyTest {
    @Test
    fun `seven base pets in order, no premium pages`() {
        assertEquals(
            listOf(
                PetType.CORGI, PetType.BLOOP, PetType.NUBE_MICHI, PetType.JELLY,
                PetType.GINGER, PetType.PATITO, PetType.MOKI,
            ),
            OnboardingCarouselPolicy.pages,
        )
    }

    @Test
    fun `carousel only on a genuine first run`() {
        assertTrue(OnboardingCarouselPolicy.shouldShow(false, false))
        assertFalse(OnboardingCarouselPolicy.shouldShow(true, false))
        assertFalse(OnboardingCarouselPolicy.shouldShow(false, true))
        assertFalse(OnboardingCarouselPolicy.shouldShow(true, true))
    }

    @Test
    fun `care counters alone count as existing progress`() {
        fun progress(
            feed: Int = 0,
            play: Int = 0,
            touch: Int = 0,
        ): Boolean = OnboardingCarouselPolicy.hasExistingProgress(
            hasSavedSelection = false,
            hasSelectedAt = false,
            adoptedAt = 0L,
            nickname = "",
            feedCount = feed,
            playCount = play,
            touchCount = touch,
        )
        // A legacy user with care but no selection or nickname: no carousel.
        assertFalse(progress())
        assertTrue(progress(feed = 1))
        assertTrue(progress(play = 3))
        assertTrue(progress(touch = 2))
        assertFalse(
            OnboardingCarouselPolicy.shouldShow(
                hasSeenIntroduction = false,
                hasExistingProgress = progress(feed = 5),
            ),
        )
    }

    @Test
    fun `selection adoption and nickname still count as progress`() {
        fun progress(
            saved: Boolean = false,
            selectedAt: Boolean = false,
            adoptedAt: Long = 0L,
            nickname: String = "",
        ): Boolean = OnboardingCarouselPolicy.hasExistingProgress(
            hasSavedSelection = saved,
            hasSelectedAt = selectedAt,
            adoptedAt = adoptedAt,
            nickname = nickname,
            feedCount = 0,
            playCount = 0,
            touchCount = 0,
        )
        assertTrue(progress(saved = true))
        assertTrue(progress(selectedAt = true))
        assertTrue(progress(adoptedAt = 1L))
        assertTrue(progress(nickname = "Mochi"))
        assertFalse(progress(nickname = "  "))
    }

    @Test
    fun `page is clamped to the carousel range`() {
        assertEquals(0, OnboardingCarouselPolicy.clampPage(-3))
        assertEquals(6, OnboardingCarouselPolicy.clampPage(99))
        assertEquals(PetType.CORGI, OnboardingCarouselPolicy.petAt(-1))
        assertEquals(PetType.MOKI, OnboardingCarouselPolicy.petAt(42))
        assertTrue(OnboardingCarouselPolicy.isLastPage(6))
        assertFalse(OnboardingCarouselPolicy.isLastPage(0))
    }

    @Test
    fun `scroll offset maps to the nearest page`() {
        assertEquals(0, OnboardingCarouselPolicy.pageForOffset(0, 1000))
        assertEquals(0, OnboardingCarouselPolicy.pageForOffset(499, 1000))
        assertEquals(1, OnboardingCarouselPolicy.pageForOffset(500, 1000))
        assertEquals(3, OnboardingCarouselPolicy.pageForOffset(3100, 1000))
        assertEquals(6, OnboardingCarouselPolicy.pageForOffset(99999, 1000))
        assertEquals(0, OnboardingCarouselPolicy.pageForOffset(500, 0))
    }

    @Test
    fun `ltr page follows the outgoing page sliding left`() {
        fun page(first: Int, left: Int): Int =
            OnboardingCarouselPolicy.pageForFirstVisible(first, left, 1000, isRtl = false)
        assertEquals(0, page(0, 0))
        assertEquals(0, page(0, -499))
        assertEquals(1, page(0, -500))
        assertEquals(1, page(1, 0))
        // Swiping back: page 0 re-enters from the left, first visible is 0
        // with a negative left edge until it settles.
        assertEquals(1, page(0, -600))
        assertEquals(0, page(0, -400))
        assertEquals(6, page(6, 0))
    }

    @Test
    fun `rtl page follows the outgoing page sliding right`() {
        fun page(first: Int, left: Int): Int =
            OnboardingCarouselPolicy.pageForFirstVisible(first, left, 1000, isRtl = true)
        assertEquals(0, page(0, 0))
        assertEquals(0, page(0, 499))
        assertEquals(1, page(0, 500))
        assertEquals(1, page(1, 0))
        // Swiping back to page 0: it re-enters from the right, so the first
        // visible page is 0 with a large positive left edge that shrinks.
        assertEquals(1, page(0, 600))
        assertEquals(0, page(0, 400))
        assertEquals(6, page(6, 0))
        assertEquals(3, OnboardingCarouselPolicy.pageForFirstVisible(3, 0, 0, isRtl = true))
    }

    @Test
    fun `artwork shrinks to the available height but never grows past design`() {
        assertEquals(260, OnboardingCarouselPolicy.artworkSizePx(1000, 1000, 260))
        assertEquals(150, OnboardingCarouselPolicy.artworkSizePx(1000, 150, 260))
        assertEquals(200, OnboardingCarouselPolicy.artworkSizePx(200, 1000, 260))
        assertEquals(0, OnboardingCarouselPolicy.artworkSizePx(1000, -10, 260))
    }
}
