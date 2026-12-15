package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType

/**
 * Pure logic for the first-run companion carousel: which pets are pages,
 * how a scroll position maps to a page, and when the carousel may show.
 * Kept free of Android views so it is unit-testable.
 */
object OnboardingCarouselPolicy {
    val pages: List<PetType> = OnboardingPolicy.basePets

    /** The carousel is only for a genuine first run: never over progress. */
    fun shouldShow(hasSeenIntroduction: Boolean, hasExistingProgress: Boolean): Boolean =
        !hasSeenIntroduction && !hasExistingProgress

    /** Clamps any reported page (scroll, restore, accessibility) to range. */
    fun clampPage(page: Int): Int = page.coerceIn(0, pages.lastIndex)

    fun petAt(page: Int): PetType = pages[clampPage(page)]

    /**
     * Page nearest to a horizontal scroll offset, for snap reporting.
     * A non-positive page width (layout not measured yet) keeps page 0.
     */
    fun pageForOffset(offsetPx: Int, pageWidthPx: Int): Int {
        if (pageWidthPx <= 0) return 0
        val nearest = (offsetPx + pageWidthPx / 2) / pageWidthPx
        return clampPage(nearest)
    }

    fun isLastPage(page: Int): Boolean = clampPage(page) == pages.lastIndex
}
