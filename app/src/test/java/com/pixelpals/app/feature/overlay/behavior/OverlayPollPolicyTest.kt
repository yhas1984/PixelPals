package com.pixelpals.app.feature.overlay.behavior

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M11: la política pura del tick solo lanza consultas caras cuando el overlay es
 * elegible; el resto del tiempo aplica el estado cacheado y espera a los
 * listeners de estado.
 */
class OverlayPollPolicyTest {

    private fun eligible(): OverlayPollPolicy.Input = OverlayPollPolicy.Input(
        isViewAttached = true,
        isScreenOn = true,
        isKeyguardKnown = true,
        isKeyguardLocked = false,
        isOwnAppForeground = false,
        isManuallyHidden = false,
        isCareRoomVisible = false,
        isOnExpedition = false,
        isBillingFlowActive = false,
    )

    @Test
    fun eligibleOverlayPollsEveryFourSecondsToDetectAppChanges() {
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(eligible())
        assertTrue("Con el overlay elegible hay que sondear", decision.runPoll)
        assertEquals(OverlayPollPolicy.ACTIVE_INTERVAL_MS, decision.nextIntervalMs)
        assertEquals(4_000L, decision.nextIntervalMs)
    }

    @Test
    fun knownHiddenCausesSkipForegroundQueriesAndKeepTheLightPermissionTick() {
        val hiddenInputs: List<Pair<String, OverlayPollPolicy.Input>> = listOf(
            "app propia en primer plano" to eligible().copy(isOwnAppForeground = true),
            "ocultar manual" to eligible().copy(isManuallyHidden = true),
            "sala de cuidados" to eligible().copy(isCareRoomVisible = true),
            "expedición" to eligible().copy(isOnExpedition = true),
            "checkout de Google Play" to eligible().copy(isBillingFlowActive = true),
        )
        for ((name: String, input: OverlayPollPolicy.Input) in hiddenInputs) {
            val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(input)
            assertFalse("$name no debe consultar UsageStats/AppOps/IME", decision.runPoll)
            assertEquals("$name mantiene el tick ligero de permiso", OverlayPollPolicy.HIDDEN_TICK_INTERVAL_MS, decision.nextIntervalMs)
        }
    }

    @Test
    fun screenOffStopsPollingUntilScreenOnReevaluates() {
        val screenOff: OverlayPollPolicy.Input = eligible().copy(isScreenOn = false)
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(screenOff)
        assertFalse(decision.runPoll)
        assertEquals(OverlayPollPolicy.SCREEN_OFF_INTERVAL_MS, decision.nextIntervalMs)
        assertFalse(
            "La pantalla apagada tiene prioridad sobre el keyguard",
            OverlayPollPolicy.decide(screenOff.copy(isKeyguardKnown = true, isKeyguardLocked = true)).runPoll,
        )
        assertEquals(
            OverlayPollPolicy.SCREEN_OFF_INTERVAL_MS,
            OverlayPollPolicy.decide(screenOff.copy(isKeyguardKnown = true, isKeyguardLocked = true)).nextIntervalMs,
        )
    }

    @Test
    fun keyguardLockedKeepsOnlyASlowKeyguardSafetyPoll() {
        val locked: OverlayPollPolicy.Input = eligible().copy(isKeyguardKnown = true, isKeyguardLocked = true)
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(locked)
        assertTrue("Sondeo lento de keyguard para detectar desbloqueos perdidos", decision.runPoll)
        assertEquals(OverlayPollPolicy.KEYGUARD_INTERVAL_MS, decision.nextIntervalMs)
        assertTrue(decision.nextIntervalMs > OverlayPollPolicy.ACTIVE_INTERVAL_MS)
    }

    @Test
    fun unknownKeyguardAfterScreenOnPollsImmediatelyUnlessOwnAppIsForeground() {
        val afterScreenOn: OverlayPollPolicy.Input = eligible().copy(isKeyguardKnown = false, isKeyguardLocked = true)
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(afterScreenOn)
        assertTrue("Tras SCREEN_ON hay que confirmar keyguard/foreground cuanto antes", decision.runPoll)
        assertEquals(OverlayPollPolicy.ACTIVE_INTERVAL_MS, decision.nextIntervalMs)
        val ownApp: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(
            afterScreenOn.copy(isOwnAppForeground = true),
        )
        assertFalse("Con la app propia delante no se consulta el primer plano", ownApp.runPoll)
        assertEquals(OverlayPollPolicy.HIDDEN_TICK_INTERVAL_MS, ownApp.nextIntervalMs)
    }

    @Test
    fun detachedViewStopsPolling() {
        val detached: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(eligible().copy(isViewAttached = false))
        assertFalse(detached.runPoll)
        assertEquals(OverlayPollPolicy.DETACHED_INTERVAL_MS, detached.nextIntervalMs)
        assertEquals(
            OverlayPollPolicy.DETACHED_INTERVAL_MS,
            OverlayPollPolicy.decide(
                eligible().copy(isViewAttached = false, isScreenOn = false, isKeyguardLocked = true, isKeyguardKnown = true),
            ).nextIntervalMs,
        )
    }
}
