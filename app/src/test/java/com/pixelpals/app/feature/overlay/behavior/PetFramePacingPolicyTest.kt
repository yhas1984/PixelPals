package com.pixelpals.app.feature.overlay.behavior

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B3: la cadencia de frames es pura y verificable; el descanso programado no
 * debe mantener el bucle a 60 fps toda la noche aunque haya una burbuja o una
 * reacción a tesoro pendientes.
 */
class PetFramePacingPolicyTest {

    private fun input(): PetFramePacingPolicy.Input = PetFramePacingPolicy.Input(
        isReducedMotion = false,
        isScheduledSleeping = false,
        isDesktopCareActive = false,
        isIdle = true,
        hasBubble = false,
        hasTreasureReaction = false,
        hasWindowMoved = false,
        hasAnimatedCosmetic = false,
    )

    @Test
    fun deepIdleAndCosmeticOnlyUseSlowPacing() {
        assertEquals(PetFramePacingPolicy.IDLE_INTERVAL_MS, PetFramePacingPolicy.nextFrameDelayMs(input()))
        assertEquals(
            PetFramePacingPolicy.COSMETIC_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(input().copy(hasAnimatedCosmetic = true)),
        )
    }

    @Test
    fun gesturesAnimateAtThirtyFpsUntilSleepOrReducedMotion() {
        val active = input().copy(hasPauseGesture = true)
        assertEquals(33L, PetFramePacingPolicy.nextFrameDelayMs(active))
        assertEquals(100L, PetFramePacingPolicy.nextFrameDelayMs(active.copy(isReducedMotion = true)))
        assertEquals(100L, PetFramePacingPolicy.nextFrameDelayMs(active.copy(isScheduledSleeping = true)))
    }

    @Test
    fun visibleActivityRunsAtSixtyFps() {
        val activeInputs: List<PetFramePacingPolicy.Input> = listOf(
            input().copy(isDesktopCareActive = true),
            input().copy(isIdle = false),
            input().copy(hasBubble = true),
            input().copy(hasTreasureReaction = true),
            input().copy(hasWindowMoved = true),
        )
        for (activeInput: PetFramePacingPolicy.Input in activeInputs) {
            assertEquals(PetFramePacingPolicy.ACTIVE_INTERVAL_MS, PetFramePacingPolicy.nextFrameDelayMs(activeInput))
        }
    }

    @Test
    fun scheduledSleepNeverStaysAtSixtyFpsAllNight() {
        val sleeping: PetFramePacingPolicy.Input = input().copy(
            isScheduledSleeping = true,
            hasBubble = true,
            hasTreasureReaction = true,
            hasAnimatedCosmetic = true,
            hasWindowMoved = true,
        )
        assertEquals(
            "El descanso programado debe bajar a 10 fps aunque queden timers visuales",
            PetFramePacingPolicy.SLEEP_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(sleeping),
        )
    }

    @Test
    fun reducedMotionRunsAtTenFpsOnlyWhileCalmIdle() {
        assertEquals(
            PetFramePacingPolicy.REDUCED_MOTION_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(input().copy(isReducedMotion = true)),
        )
        assertEquals(
            PetFramePacingPolicy.ACTIVE_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(input().copy(isReducedMotion = true, isIdle = false)),
        )
        assertEquals(
            PetFramePacingPolicy.ACTIVE_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(input().copy(isReducedMotion = true, isDesktopCareActive = true)),
        )
    }

    @Test
    fun nonIdleStatesStayActiveEvenIfScheduledSleepIsStale() {
        assertEquals(
            PetFramePacingPolicy.ACTIVE_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(
                input().copy(isScheduledSleeping = true, isIdle = false),
            ),
        )
        assertEquals(
            PetFramePacingPolicy.ACTIVE_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(
                input().copy(isScheduledSleeping = true, isDesktopCareActive = true),
            ),
        )
    }

    @Test
    fun telaAutonomousMovementUsesCalmPacingAndActiveInteractionsStayAtSixty() {
        val telaMoving: PetFramePacingPolicy.Input = input().copy(isIdle = false, isCalmTela = true)
        assertEquals(
            PetFramePacingPolicy.TELA_CALM_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(telaMoving),
        )
        assertEquals(
            "Tela autonomous window movement stays at calm pacing",
            PetFramePacingPolicy.TELA_CALM_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(telaMoving.copy(hasWindowMoved = true)),
        )
        for (activeInput: PetFramePacingPolicy.Input in listOf(
            telaMoving.copy(isDesktopCareActive = true),
            telaMoving.copy(hasBubble = true),
            telaMoving.copy(hasTreasureReaction = true),
            telaMoving.copy(hasUserTouch = true),
        )) {
            assertEquals(
                PetFramePacingPolicy.ACTIVE_INTERVAL_MS,
                PetFramePacingPolicy.nextFrameDelayMs(activeInput),
            )
        }
        assertEquals(
            PetFramePacingPolicy.REDUCED_MOTION_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(telaMoving.copy(isReducedMotion = true)),
        )
        assertEquals(
            PetFramePacingPolicy.SLEEP_INTERVAL_MS,
            PetFramePacingPolicy.nextFrameDelayMs(telaMoving.copy(isScheduledSleeping = true)),
        )
    }
}
