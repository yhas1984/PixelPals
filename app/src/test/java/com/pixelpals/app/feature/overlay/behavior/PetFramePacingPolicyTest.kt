package com.pixelpals.app.feature.overlay.behavior

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * B3: la cadencia de frames es pura y verificable; el descanso programado no
 * debe mantener el bucle a 60 fps toda la noche aunque haya una burbuja o una
 * reacción a tesoro pendientes.
 */
class PetFramePacingPolicyTest {
    @Test fun awakeIdleAnimationYieldsToRestInputAndMovement() {
        val idle = input().copy(animatedIdle = true)
        fun delay(value: PetFramePacingPolicy.Input) = PetFramePacingPolicy.nextFrameDelayMs(value)
        assertEquals(66L, delay(idle))
        assertEquals(83L, delay(idle.copy(animatedIdle = false)))
        assertEquals(100L, delay(idle.copy(isReducedMotion = true)))
        assertEquals(100L, delay(idle.copy(isScheduledSleeping = true)))
        assertEquals(16L, delay(idle.copy(hasUserTouch = true)))
        assertEquals(16L, delay(idle.copy(isDesktopCareActive = true)))
        assertEquals(16L, delay(idle.copy(hasBubble = true)))
        assertEquals(16L, delay(idle.copy(isIdle = false)))
        assertEquals(33L, delay(idle.copy(ambient = true, hasWindowMoved = true)))
    }

    @Test fun corgiStrideKeepsHalfTheHorizontalMarginAndCapsAtFivePercent() {
        assertEquals(0, PetFramePacingPolicy.corgiStrideLimit(0, 240))
        assertEquals(7, PetFramePacingPolicy.corgiStrideLimit(15, 240))
        assertEquals(12, PetFramePacingPolicy.corgiStrideLimit(30, 240))
        assertEquals(12, PetFramePacingPolicy.corgiStrideLimit(100, 240))
    }

    @Test fun smallTranslationsStayInsideTheExistingMarginOnBothAxes() {
        assertEquals(true, PetFramePacingPolicy.fitsLocalMove(-8, 8, 30, 240))
        assertEquals(false, PetFramePacingPolicy.fitsLocalMove(8, -9, 30, 240))
        assertEquals(false, PetFramePacingPolicy.fitsLocalMove(9, 0, 60, 240))
        assertEquals(false, PetFramePacingPolicy.fitsLocalMove(1, 0, 0, 240))
        assertEquals(false, PetFramePacingPolicy.fitsLocalMove(-4, 2, 9, 240))
    }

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
    fun calmMotionAndBubbleFadeYieldImmediatelyToTouchOrCare() {
        val calm = input().copy(ambient = true, hasBubble = true)
        val walk = input().copy(ambient = true, hasWindowMoved = true)
        for (state in listOf(calm, walk)) {
            assertEquals(33L, PetFramePacingPolicy.nextFrameDelayMs(state))
            assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(state.copy(hasUserTouch = true)))
            assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(state.copy(isDesktopCareActive = true)))
            assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(state.copy(hasTreasureReaction = true)))
            assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(state.copy(isIdle = false)))
        }
    }

    @Test
    fun stationaryFadeYieldsToTouchAndDoesNotSlowMotionOrBubbleEntry() {
        val fade = input().copy(stationaryFade = true, ambient = true, hasBubble = true)
        assertEquals(50L, PetFramePacingPolicy.nextFrameDelayMs(fade))
        assertEquals(33L, PetFramePacingPolicy.nextFrameDelayMs(fade.copy(hasWindowMoved = true)))
        assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(fade.copy(hasUserTouch = true)))
        assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(fade.copy(ambient = false)))
        assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(fade.copy(isDesktopCareActive = true)))
    }

    @Test
    fun telaOnlySlowsWhileHangingWithoutEffectOrInput() {
        val hang = input().copy(isCalmTela = true, ambient = true, gentlyHanging = true)
        assertEquals(83L, PetFramePacingPolicy.nextFrameDelayMs(hang))
        assertEquals(33L, PetFramePacingPolicy.nextFrameDelayMs(hang.copy(hasWindowMoved = true)))
        assertEquals(33L, PetFramePacingPolicy.nextFrameDelayMs(hang.copy(hasAnimatedCosmetic = true)))
        assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(hang.copy(hasUserTouch = true)))
        assertEquals(16L, PetFramePacingPolicy.nextFrameDelayMs(hang.copy(isDesktopCareActive = true)))
    }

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
