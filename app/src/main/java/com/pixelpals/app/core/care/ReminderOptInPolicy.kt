package com.pixelpals.app.core.care

data class ReminderOptInInput(
    val hasUserChoice: Boolean,
    val permissionGranted: Boolean,
    val careMoments: Int,
    val promptCount: Int,
    val lastPromptAt: Long,
    val now: Long,
)

/**
 * When to offer care reminders. Only after the user has actually cared for
 * their companion (a moment of value), never on first launch, at most twice
 * with a long cooldown, and never once they have chosen or inherited an active
 * preference. Declining records an explicit choice (see
 * PetCareReminderPreferences.setEnabled(false)); Settings always remains
 * available either way.
 *
 * Conceder el permiso de notificaciones ya no activa los recordatorios ni
 * descarta la oferta: el opt-in es explícito. Por eso la oferta sigue siendo
 * válida aunque el permiso ya esté concedido (Android ≤12, donde viene
 * concedido por defecto, o permiso concedido desde Ajustes sin activar el
 * switch). [ReminderOptInInput.permissionGranted] se conserva por compatibilidad
 * con los llamadores, pero no decide la oferta.
 */
class ReminderOptInPolicy {
    fun shouldOffer(input: ReminderOptInInput): Boolean {
        if (input.hasUserChoice) return false
        if (input.careMoments < MIN_CARE_MOMENTS) return false
        if (input.promptCount >= MAX_PROMPTS) return false
        if (input.lastPromptAt > 0L && input.now - input.lastPromptAt < PROMPT_COOLDOWN_MILLIS) return false
        return true
    }

    companion object {
        const val MIN_CARE_MOMENTS: Int = 2
        const val MAX_PROMPTS: Int = 2
        const val PROMPT_COOLDOWN_MILLIS: Long = 30L * 24L * 60L * 60L * 1_000L
    }
}
