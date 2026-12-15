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
                PetType.BLOOP, PetType.NUBE_MICHI, PetType.JELLY, PetType.CORGI,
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
    fun `page is clamped to the carousel range`() {
        assertEquals(0, OnboardingCarouselPolicy.clampPage(-3))
        assertEquals(6, OnboardingCarouselPolicy.clampPage(99))
        assertEquals(PetType.BLOOP, OnboardingCarouselPolicy.petAt(-1))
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
}
