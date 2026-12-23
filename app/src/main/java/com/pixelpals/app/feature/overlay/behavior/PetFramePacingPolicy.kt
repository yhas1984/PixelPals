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
 * - 30 fps en el movimiento autónomo de Tela (camina/teje sin cuidado, burbuja,
 *   tesoro ni arrastre): su animación es continua y no necesita 60 fps.
 */
object PetFramePacingPolicy {
    const val ACTIVE_INTERVAL_MS: Long = 16L
    const val COSMETIC_INTERVAL_MS: Long = 33L
    const val IDLE_INTERVAL_MS: Long = 83L
    const val SLEEP_INTERVAL_MS: Long = 100L
    const val REDUCED_MOTION_INTERVAL_MS: Long = 100L
    const val TELA_CALM_INTERVAL_MS: Long = 33L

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
    )

    fun nextFrameDelayMs(input: Input): Long {
        val isCalmIdle: Boolean = input.isIdle && !input.isDesktopCareActive
        if (input.isReducedMotion && isCalmIdle) return REDUCED_MOTION_INTERVAL_MS
        if (input.isScheduledSleeping && isCalmIdle) return SLEEP_INTERVAL_MS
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
        return IDLE_INTERVAL_MS
    }
}
