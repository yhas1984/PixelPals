package com.pixelpals.app.core.onboarding

import com.pixelpals.app.core.domain.PetType

/**
 * Pure logic for the first-run companion carousel: which pets are pages,
 * how a scroll position maps to a page, and when the carousel may show.
 * Kept free of Android views so it is unit-testable.
 */
object OnboardingCarouselPolicy {
    // Corgi leads: it is the face of PixelPals, so it is the first page
    // and the page the carousel opens on; the rest keep their order.
    val pages: List<PetType> =
        listOf(PetType.CORGI) + OnboardingPolicy.basePets.filter { it != PetType.CORGI }

    /** The carousel is only for a genuine first run: never over progress. */
    fun shouldShow(hasSeenIntroduction: Boolean, hasExistingProgress: Boolean): Boolean =
        !hasSeenIntroduction && !hasExistingProgress

    /**
     * Any trace of an existing companion counts as progress, including care
     * given before pet selection or nicknames existed: a long-time user who
     * has fed, played with or touched their pet must never be asked to adopt
     * again just because those newer markers are missing.
     */
    fun hasExistingProgress(
        hasSavedSelection: Boolean,
        hasSelectedAt: Boolean,
        adoptedAt: Long,
        nickname: String,
        feedCount: Int,
        playCount: Int,
        touchCount: Int,
    ): Boolean =
        hasSavedSelection || hasSelectedAt || adoptedAt > 0L || nickname.isNotBlank() ||
            feedCount > 0 || playCount > 0 || touchCount > 0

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

    /**
     * Page nearest to the current scroll position, from the first visible
     * page and where its left edge sits. In LTR the outgoing page slides
     * left (negative left edge) as the offset grows; in RTL the pager is
     * mirrored, page 0 starts at the right and the outgoing page slides
     * right (positive left edge), so the sign flips. Getting this wrong
     * leaves the adopt button and dots one page behind in RTL locales.
     */
    fun pageForFirstVisible(
        firstVisible: Int,
        childLeftPx: Int,
        pageWidthPx: Int,
        isRtl: Boolean,
    ): Int {
        if (pageWidthPx <= 0) return clampPage(firstVisible)
        val offsetPx = if (isRtl) {
            firstVisible * pageWidthPx + childLeftPx
        } else {
            firstVisible * pageWidthPx - childLeftPx
        }
        return pageForOffset(offsetPx, pageWidthPx)
    }

    /**
     * Square artwork size that fits the space a page actually has (short
     * landscape windows, split screen, large fonts) without ever growing
     * past the designed maximum, so portrait keeps its intended size.
     */
    fun artworkSizePx(availableWidthPx: Int, availableHeightPx: Int, maxSizePx: Int): Int =
        minOf(availableWidthPx, availableHeightPx, maxSizePx).coerceAtLeast(0)

    fun isLastPage(page: Int): Boolean = clampPage(page) == pages.lastIndex
}
