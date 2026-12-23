package com.pixelpals.app.feature.overlay.behavior

/**
 * Entrada pura para decidir si la mascota debe mostrarse en el overlay.
 *
 * Todos los campos se mantienen en el hilo principal; [hasUsageAccess] y
 * [launcherForeground] son el último resultado cacheado del sondeo en segundo
 * plano (`null` = todavía desconocido).
 */
data class OverlayVisibilityState(
    val onExpedition: Boolean = false,
    val manuallyHidden: Boolean = false,
    val screenOn: Boolean = true,
    val keyguardLocked: Boolean = false,
    val careRoomVisible: Boolean = false,
    val ownAppForeground: Boolean = false,
    val billingFlowActive: Boolean = false,
    val hasUsageAccess: Boolean? = null,
    val launcherForeground: Boolean? = null,
)

/**
 * Política pura de visibilidad del overlay (A4/M4/M11).
 *
 * - Las causas duras ocultan la mascota y la nube de cuidados: expedición,
 *   ocultar manual, pantalla apagada, keyguard bloqueado, sala de cuidados,
 *   app propia en primer plano y checkout de Google Play (M4).
 * - Sin acceso de uso concedido (o aún sin respuesta) se conserva el
 *   comportamiento histórico: visible salvo causa dura.
 * - Con acceso de uso solo se muestra cuando el lanzador está en primer plano;
 *   un valor desconocido oculta para no tapar otras apps.
 */
object OverlayVisibilityPolicy {
    /** Home's room owner and the foreground callback may arrive in either order. */
    internal fun canHandOffStory(state: OverlayVisibilityState): Boolean =
        (state.ownAppForeground || state.careRoomVisible) &&
            !isHardHidden(state.copy(ownAppForeground = false, careRoomVisible = false))

    fun shouldShow(state: OverlayVisibilityState): Boolean {
        if (isHardHidden(state)) return false
        if (state.hasUsageAccess != true) return true
        return state.launcherForeground == true
    }

    fun effectiveVisible(state: OverlayVisibilityState, visible: Boolean): Boolean =
        visible && !isHardHidden(state)

    private fun isHardHidden(state: OverlayVisibilityState): Boolean =
        state.onExpedition ||
            state.manuallyHidden ||
            !state.screenOn ||
            state.keyguardLocked ||
            state.careRoomVisible ||
            state.ownAppForeground ||
            state.billingFlowActive
}
