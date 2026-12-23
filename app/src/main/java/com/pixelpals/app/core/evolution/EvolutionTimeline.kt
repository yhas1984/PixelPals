package com.pixelpals.app.core.evolution

import kotlin.math.abs
import kotlin.math.sin

/** Pure timing for the Corgi evolution cutscene. */
object EvolutionTimeline {
    // Full cutscene.
    const val DURATION_MS = 9600L
    const val FADE_IN_MS = 500L
    const val CHARGE_START_MS = 1200L
    const val REVEAL_MS = 4600L
    const val SETTLE_MS = 900L
    const val TITLE_START_MS = 5700L
    const val TITLE_FADE_MS = 500L
    const val CELEBRATION_START_MS = 6400L
    const val CELEBRATION_FADE_MS = 700L
    const val FLASH_HALF_WINDOW_MS = 240L

    // Reduced-motion cutscene: fade, crossfade to adult, title and badge; no flash or particles.
    const val REDUCED_DURATION_MS = 2600L
    const val REDUCED_FADE_IN_MS = 300L
    const val REDUCED_CROSSFADE_START_MS = 450L
    const val REDUCED_CROSSFADE_MS = 650L
    const val REDUCED_TITLE_START_MS = 750L
    const val REDUCED_TITLE_FADE_MS = 450L
    const val REDUCED_BADGE_START_MS = 1250L
    const val REDUCED_BADGE_FADE_MS = 450L

    fun durationMs(reducedMotion: Boolean): Long =
        if (reducedMotion) REDUCED_DURATION_MS else DURATION_MS

    fun elapsed(elapsedMs: Long): Long = elapsedMs.coerceIn(0L, DURATION_MS)

    fun reducedElapsed(elapsedMs: Long): Long = elapsedMs.coerceIn(0L, REDUCED_DURATION_MS)

    fun isAdult(elapsedMs: Long): Boolean = elapsedMs >= REVEAL_MS

    fun isComplete(elapsedMs: Long): Boolean = elapsedMs >= DURATION_MS

    fun reducedIsComplete(elapsedMs: Long): Boolean = elapsedMs >= REDUCED_DURATION_MS

    fun fadeInAlpha(elapsedMs: Long): Float =
        smoothStep((elapsedMs.toFloat() / FADE_IN_MS).coerceIn(0f, 1f))

    fun chargeProgress(elapsedMs: Long): Float =
        ((elapsedMs - CHARGE_START_MS).toFloat() / (REVEAL_MS - CHARGE_START_MS)).coerceIn(0f, 1f)

    /** Three ascending energy beats while the baby charges. */
    fun chargePulse(elapsedMs: Long): Float {
        if (elapsedMs < CHARGE_START_MS || elapsedMs >= REVEAL_MS) return 0f
        return abs(sin(chargeProgress(elapsedMs) * 3f * Math.PI.toFloat()))
    }

    fun flashAlpha(elapsedMs: Long): Float {
        val distance = abs(elapsedMs - REVEAL_MS).toFloat()
        if (distance >= FLASH_HALF_WINDOW_MS) return 0f
        return 0.86f * smoothStep(1f - distance / FLASH_HALF_WINDOW_MS)
    }

    fun titleAlpha(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - TITLE_START_MS).toFloat() / TITLE_FADE_MS).coerceIn(0f, 1f))

    fun settleProgress(elapsedMs: Long): Float =
        ((elapsedMs - REVEAL_MS).toFloat() / SETTLE_MS).coerceIn(0f, 1f)

    fun stageLabelBlend(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - REVEAL_MS + 160L).toFloat() / 360f).coerceIn(0f, 1f))

    fun celebrationProgress(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - CELEBRATION_START_MS).toFloat() / CELEBRATION_FADE_MS).coerceIn(0f, 1f))

    // Reduced-motion timeline: the pet crossfades to adult early and the title/badge follow.
    fun reducedFadeInAlpha(elapsedMs: Long): Float =
        smoothStep((elapsedMs.toFloat() / REDUCED_FADE_IN_MS).coerceIn(0f, 1f))

    fun reducedAdultBlend(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - REDUCED_CROSSFADE_START_MS).toFloat() / REDUCED_CROSSFADE_MS).coerceIn(0f, 1f))

    fun reducedTitleAlpha(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - REDUCED_TITLE_START_MS).toFloat() / REDUCED_TITLE_FADE_MS).coerceIn(0f, 1f))

    fun reducedBadgeAlpha(elapsedMs: Long): Float =
        smoothStep(((elapsedMs - REDUCED_BADGE_START_MS).toFloat() / REDUCED_BADGE_FADE_MS).coerceIn(0f, 1f))

    private fun smoothStep(value: Float): Float = value * value * (3f - 2f * value)
}
