package com.pixelpals.app.core.care

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderOptInPolicyTest {
    private val policy = ReminderOptInPolicy()

    @Test
    fun shouldOffer_afterCareMomentsWithoutChoice() {
        assertTrue(policy.shouldOffer(input(careMoments = 2)))
    }

    @Test
    fun shouldOffer_notBeforeValueMoment() {
        assertFalse(policy.shouldOffer(input(careMoments = 1)))
    }

    @Test
    fun shouldOffer_notAfterUserChoice() {
        assertFalse(policy.shouldOffer(input(hasUserChoice = true)))
    }

    @Test
    fun shouldOffer_evenWhenPermissionAlreadyGrantedWithoutChoice() {
        // El permiso por si solo ya no activa recordatorios (Android <=12 lo trae
        // concedido por defecto); sin eleccion la oferta sigue siendo valida.
        assertTrue(policy.shouldOffer(input(permissionGranted = true)))
    }

    @Test
    fun shouldOffer_notWhenChoiceWasInheritedOrDeclined() {
        assertFalse(policy.shouldOffer(input(hasUserChoice = true, permissionGranted = true)))
        assertFalse(policy.shouldOffer(input(hasUserChoice = true, permissionGranted = false)))
    }

    @Test
    fun shouldOffer_respectsCooldownAndMaxPrompts() {
        assertFalse(
            policy.shouldOffer(
                input(promptCount = 1, lastPromptAt = NOW - ReminderOptInPolicy.PROMPT_COOLDOWN_MILLIS + 1L),
            ),
        )
        assertTrue(
            policy.shouldOffer(
                input(promptCount = 1, lastPromptAt = NOW - ReminderOptInPolicy.PROMPT_COOLDOWN_MILLIS),
            ),
        )
        assertFalse(policy.shouldOffer(input(promptCount = ReminderOptInPolicy.MAX_PROMPTS)))
    }

    private fun input(
        hasUserChoice: Boolean = false,
        permissionGranted: Boolean = false,
        careMoments: Int = 3,
        promptCount: Int = 0,
        lastPromptAt: Long = 0L,
    ): ReminderOptInInput = ReminderOptInInput(
        hasUserChoice = hasUserChoice,
        permissionGranted = permissionGranted,
        careMoments = careMoments,
        promptCount = promptCount,
        lastPromptAt = lastPromptAt,
        now = NOW,
    )

    private companion object {
        const val NOW: Long = 1_800_000_000_000L
    }
}
