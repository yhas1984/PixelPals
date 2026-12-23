package com.pixelpals.app.feature.overlay.behavior

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M4/M11: la política pura oculta el overlay por causas duras (incluido el
 * checkout de Google Play) y solo lo muestra en el lanzador cuando hay acceso
 * de uso concedido.
 */
class OverlayVisibilityPolicyTest {
    @Test fun eitherHomeCallbackTransfersTheStoryUnlessAnotherReasonHidesThePet() {
        val home = noAccessState().copy(ownAppForeground = true)
        assertTrue(OverlayVisibilityPolicy.canHandOffStory(home))
        assertTrue(OverlayVisibilityPolicy.canHandOffStory(home.copy(careRoomVisible = true)))
        assertTrue(OverlayVisibilityPolicy.canHandOffStory(noAccessState().copy(careRoomVisible = true)))
        for (blocked in listOf(noAccessState(), home.copy(manuallyHidden = true), home.copy(screenOn = false),
            home.copy(keyguardLocked = true), home.copy(onExpedition = true), home.copy(billingFlowActive = true))) {
            assertFalse(OverlayVisibilityPolicy.canHandOffStory(blocked))
        }
    }

    private fun noAccessState(): OverlayVisibilityState = OverlayVisibilityState(
        onExpedition = false,
        manuallyHidden = false,
        screenOn = true,
        keyguardLocked = false,
        careRoomVisible = false,
        ownAppForeground = false,
        billingFlowActive = false,
        hasUsageAccess = false,
        launcherForeground = null,
    )

    private fun launcherState(): OverlayVisibilityState = noAccessState().copy(
        hasUsageAccess = true,
        launcherForeground = true,
    )

    @Test
    fun withoutUsageAccessThePetShowsUnlessAHardCauseHidesIt() {
        assertTrue(OverlayVisibilityPolicy.shouldShow(noAccessState()))
        assertTrue(OverlayVisibilityPolicy.shouldShow(noAccessState().copy(launcherForeground = false)))
        assertTrue(OverlayVisibilityPolicy.effectiveVisible(noAccessState(), visible = true))
    }

    @Test
    fun withUsageAccessThePetOnlyShowsOnTheLauncher() {
        assertTrue(OverlayVisibilityPolicy.shouldShow(launcherState()))
        assertFalse(OverlayVisibilityPolicy.shouldShow(launcherState().copy(launcherForeground = false)))
        assertFalse(
            "Un estado de primer plano desconocido debe ocultar para no tapar otras apps",
            OverlayVisibilityPolicy.shouldShow(launcherState().copy(launcherForeground = null)),
        )
    }

    @Test
    fun eachHardCauseHidesTheOverlayEvenOnTheLauncher() {
        val base: OverlayVisibilityState = launcherState()
        val hiddenStates: List<Pair<String, OverlayVisibilityState>> = listOf(
            "expedición" to base.copy(onExpedition = true),
            "ocultar manual" to base.copy(manuallyHidden = true),
            "pantalla apagada" to base.copy(screenOn = false),
            "keyguard bloqueado" to base.copy(keyguardLocked = true),
            "sala de cuidados" to base.copy(careRoomVisible = true),
            "app propia en primer plano" to base.copy(ownAppForeground = true),
            "checkout de Google Play" to base.copy(billingFlowActive = true),
        )
        for ((name: String, state: OverlayVisibilityState) in hiddenStates) {
            assertFalse("$name debe ocultar el overlay", OverlayVisibilityPolicy.shouldShow(state))
            assertFalse(
                "$name debe ocultar también la nube de cuidados",
                OverlayVisibilityPolicy.effectiveVisible(state, visible = true),
            )
        }
    }

    @Test
    fun billingFlowSuppressionWinsOverNoUsageAccessAndCachedLauncher() {
        assertFalse(
            "El checkout de Play debe ocultar el overlay aunque no haya acceso de uso",
            OverlayVisibilityPolicy.shouldShow(noAccessState().copy(billingFlowActive = true)),
        )
        assertFalse(
            "El checkout de Play debe ocultar el overlay aunque el lanzador esté delante",
            OverlayVisibilityPolicy.shouldShow(launcherState().copy(billingFlowActive = true)),
        )
        assertTrue(
            "Al liberar el checkout se recupera la visibilidad de la política",
            OverlayVisibilityPolicy.shouldShow(launcherState().copy(billingFlowActive = false)),
        )
    }

    @Test
    fun effectiveVisibleRequiresTheExplicitVisibleFlag() {
        assertFalse(OverlayVisibilityPolicy.effectiveVisible(launcherState(), visible = false))
        assertTrue(OverlayVisibilityPolicy.effectiveVisible(launcherState(), visible = true))
    }
}
