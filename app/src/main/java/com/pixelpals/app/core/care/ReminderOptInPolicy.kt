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
 * with a long cooldown, and never once they have chosen or already granted
 * the permission. Declining is final for the cooldown; Settings always
 * remains available either way.
 */
class ReminderOptInPolicy {
    fun shouldOffer(input: ReminderOptInInput): Boolean {
        if (input.hasUserChoice || input.permissionGranted) return false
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
