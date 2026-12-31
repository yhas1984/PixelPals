package com.pixelpals.app.feature.overlay.behavior

/**
 * Política pura de cadencia de frames del overlay (B3).
 *
 * - 60 fps para interacción, movimiento rápido y comienzo de una burbuja.
 * - 30 fps durante movimiento suave, fundidos y cosméticos animados.
 * - 12 fps en idle profundo.
 * - 10 fps en descanso programado y con movimiento reducido: el descanso puede
 *   durar toda la noche y no debe mantener el bucle a 60 fps.
 * - 30 fps en el movimiento autónomo de Tela (camina/teje sin cuidado, burbuja,
 *   tesoro ni arrastre): su animación es continua y no necesita 60 fps.
 */
object PetFramePacingPolicy {
    const val ACTIVE_INTERVAL_MS: Long = 16L
    const val COSMETIC_INTERVAL_MS: Long = 33L
    private const val STATIONARY_FADE_MS: Long = 50L
    const val IDLE_INTERVAL_MS: Long = 83L
    const val SLEEP_INTERVAL_MS: Long = 100L
    const val REDUCED_MOTION_INTERVAL_MS: Long = 100L
    const val TELA_CALM_INTERVAL_MS: Long = 33L

    /** Reserve at least two thirds of the transparent margin for poses and rotation. */
    internal fun localMoveLimit(inset: Int, spriteSize: Int): Int = minOf(inset / 3, spriteSize / 30)

    internal fun fitsLocalMove(dx: Int, dy: Int, inset: Int, spriteSize: Int): Boolean {
        val limit = localMoveLimit(inset, spriteSize)
        return limit > 0 && dx in -limit..limit && dy in -limit..limit
    }

    // Keep at least half the horizontal margin on the tested Corgi outfits.
    internal fun corgiStrideLimit(inset: Int, spriteSize: Int): Int =
        minOf(inset / 2, spriteSize / 20)

    data class Input(
        val isReducedMotion: Boolean,
        val isScheduledSleeping: Boolean,
        val isDesktopCareActive: Boolean,
        val isIdle: Boolean,
        val hasBubble: Boolean,
        val hasTreasureReaction: Boolean,
        val hasWindowMoved: Boolean,
        val hasAnimatedCosmetic: Boolean,
        val isCalmTela: Boolean = false,
        val hasUserTouch: Boolean = false,
        val hasPauseGesture: Boolean = false,
        val ambient: Boolean = false,
        val gentlyHanging: Boolean = false,
        val stationaryFade: Boolean = false,
        val animatedIdle: Boolean = false,
    )

    fun nextFrameDelayMs(input: Input): Long {
        val isCalmIdle: Boolean = input.isIdle && !input.isDesktopCareActive
        if (input.isReducedMotion && isCalmIdle) return REDUCED_MOTION_INTERVAL_MS
        if (input.isScheduledSleeping && isCalmIdle) return SLEEP_INTERVAL_MS
        if (input.hasUserTouch) return ACTIVE_INTERVAL_MS
        if (input.stationaryFade && input.ambient && isCalmIdle && input.hasBubble &&
            !input.hasWindowMoved && !input.hasTreasureReaction && !input.hasAnimatedCosmetic &&
            !input.hasPauseGesture) return STATIONARY_FADE_MS
        if (input.isCalmTela && input.gentlyHanging && input.ambient && isCalmIdle &&
            !input.hasWindowMoved && !input.hasBubble && !input.hasTreasureReaction &&
            !input.hasAnimatedCosmetic && !input.hasPauseGesture) return IDLE_INTERVAL_MS
        if (input.ambient && isCalmIdle && !input.hasTreasureReaction &&
            (input.hasWindowMoved || input.hasBubble)) return COSMETIC_INTERVAL_MS
        if (input.isCalmTela &&
            !input.isDesktopCareActive &&
            !input.hasBubble &&
            !input.hasTreasureReaction &&
            !input.hasUserTouch
        ) {
            return when {
                input.isScheduledSleeping -> SLEEP_INTERVAL_MS
                input.isReducedMotion -> REDUCED_MOTION_INTERVAL_MS
                else -> TELA_CALM_INTERVAL_MS
            }
        }
        if (input.isDesktopCareActive ||
            !input.isIdle ||
            input.hasBubble ||
            input.hasTreasureReaction ||
            input.hasWindowMoved
        ) {
            return ACTIVE_INTERVAL_MS
        }
        if (input.hasAnimatedCosmetic || input.hasPauseGesture) return COSMETIC_INTERVAL_MS
        if (input.animatedIdle) return 66L
        return IDLE_INTERVAL_MS
    }
}
