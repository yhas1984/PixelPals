package com.pixelpals.app.feature.overlay.behavior

/**
 * Política pura de cadencia de frames del overlay (B3).
 *
 * - 60 fps solo con actividad visible (cuidado, estados no idle, burbuja,
 *   reacción a tesoro o movimiento de ventana).
 * - 30 fps si solo anima un cosmético envolvente (aura/float).
 * - 12 fps en idle profundo.
 * - 10 fps en descanso programado y con movimiento reducido: el descanso puede
 *   durar toda la noche y no debe mantener el bucle a 60 fps.
 */
object PetFramePacingPolicy {
    const val ACTIVE_INTERVAL_MS: Long = 16L
    const val COSMETIC_INTERVAL_MS: Long = 33L
    const val IDLE_INTERVAL_MS: Long = 83L
    const val SLEEP_INTERVAL_MS: Long = 100L
    const val REDUCED_MOTION_INTERVAL_MS: Long = 100L

    data class Input(
        val isReducedMotion: Boolean,
        val isScheduledSleeping: Boolean,
        val isDesktopCareActive: Boolean,
        val isIdle: Boolean,
        val hasBubble: Boolean,
        val hasTreasureReaction: Boolean,
        val hasWindowMoved: Boolean,
        val hasAnimatedCosmetic: Boolean,
    )

    fun nextFrameDelayMs(input: Input): Long {
        val isCalmIdle: Boolean = input.isIdle && !input.isDesktopCareActive
        if (input.isReducedMotion && isCalmIdle) return REDUCED_MOTION_INTERVAL_MS
        if (input.isScheduledSleeping && isCalmIdle) return SLEEP_INTERVAL_MS
        if (input.isDesktopCareActive ||
            !input.isIdle ||
            input.hasBubble ||
            input.hasTreasureReaction ||
            input.hasWindowMoved
        ) {
            return ACTIVE_INTERVAL_MS
        }
        if (input.hasAnimatedCosmetic) return COSMETIC_INTERVAL_MS
        return IDLE_INTERVAL_MS
    }
}
