package com.pixelpals.app.feature.overlay.behavior

/**
 * Política pura del tick periódico del overlay (M11).
 *
 * El servicio mantiene un tick ligero que comprueba el permiso de overlay para
 * detenerse si se revoca. Las consultas caras (UsageStats, AppOps, keyguard e
 * IME) solo se lanzan cuando [Decision.runPoll] es true y siempre fuera del
 * hilo principal; con el overlay oculto por una causa conocida se aplica el
 * estado cacheado y se espera a que un listener (app propia, pantalla,
 * keyguard, sala de cuidados, expedición o checkout) reevalúe la visibilidad.
 */
object OverlayPollPolicy {
    /** Overlay elegible: detecta cambios de app en ≤4-5 s. */
    const val ACTIVE_INTERVAL_MS: Long = 4_000L

    /** Overlay oculto por causa conocida: solo tick ligero de permiso. */
    const val HIDDEN_TICK_INTERVAL_MS: Long = 4_000L

    /**
     * Pantalla encendida con keyguard bloqueado: sondeo lento que solo consulta
     * KeyguardManager (sin UsageStats ni IME), como red de seguridad por si se
     * pierde ACTION_USER_PRESENT.
     */
    const val KEYGUARD_INTERVAL_MS: Long = 30_000L

    /** Pantalla apagada: sin consultas hasta ACTION_SCREEN_ON. */
    const val SCREEN_OFF_INTERVAL_MS: Long = 60_000L

    /** Vista no adjunta: el servicio está a punto de detenerse. */
    const val DETACHED_INTERVAL_MS: Long = 60_000L

    data class Input(
        val isViewAttached: Boolean,
        val isScreenOn: Boolean,
        val isKeyguardKnown: Boolean,
        val isKeyguardLocked: Boolean,
        val isOwnAppForeground: Boolean,
        val isManuallyHidden: Boolean,
        val isCareRoomVisible: Boolean,
        val isOnExpedition: Boolean,
        val isBillingFlowActive: Boolean,
    )

    data class Decision(
        val runPoll: Boolean,
        val nextIntervalMs: Long,
    )

    fun decide(input: Input): Decision = when {
        !input.isViewAttached -> Decision(runPoll = false, nextIntervalMs = DETACHED_INTERVAL_MS)
        !input.isScreenOn -> Decision(runPoll = false, nextIntervalMs = SCREEN_OFF_INTERVAL_MS)
        input.isKeyguardKnown && input.isKeyguardLocked ->
            Decision(runPoll = true, nextIntervalMs = KEYGUARD_INTERVAL_MS)
        isHiddenByKnownCause(input) ->
            Decision(runPoll = false, nextIntervalMs = HIDDEN_TICK_INTERVAL_MS)
        else -> Decision(runPoll = true, nextIntervalMs = ACTIVE_INTERVAL_MS)
    }

    private fun isHiddenByKnownCause(input: Input): Boolean =
        input.isOwnAppForeground ||
            input.isManuallyHidden ||
            input.isCareRoomVisible ||
            input.isOnExpedition ||
            input.isBillingFlowActive
}
