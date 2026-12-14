package com.pixelpals.app.notifications

import android.content.Context

/**
 * Care reminders are opt-in. New installs start disabled; the offer is made
 * after a moment of value (see ReminderOptInPolicy) or from Settings.
 * Existing users who already granted the notification permission keep their
 * reminders: an absent choice resolves to the permission they already gave.
 */
class PetCareReminderPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasUserChoice(): Boolean = prefs.contains(KEY_ENABLED)

    fun isEnabled(permissionGranted: Boolean = false): Boolean =
        if (hasUserChoice()) prefs.getBoolean(KEY_ENABLED, false) else permissionGranted

    fun setEnabled(isEnabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, isEnabled).apply()
    }

    fun careMoments(): Int = prefs.getInt(KEY_CARE_MOMENTS, 0)

    fun recordCareMoment(): Int {
        val next: Int = careMoments() + 1
        prefs.edit().putInt(KEY_CARE_MOMENTS, next).apply()
        return next
    }

    fun promptCount(): Int = prefs.getInt(KEY_PROMPT_COUNT, 0)

    fun lastPromptAt(): Long = prefs.getLong(KEY_LAST_PROMPT_AT, 0L)

    fun recordPrompt(now: Long) {
        prefs.edit()
            .putInt(KEY_PROMPT_COUNT, promptCount() + 1)
            .putLong(KEY_LAST_PROMPT_AT, now)
            .apply()
    }

    private companion object {
        const val PREFS_NAME: String = "pixelpals_care_reminders"
        const val KEY_ENABLED: String = "enabled"
        const val KEY_CARE_MOMENTS: String = "care_moments"
        const val KEY_PROMPT_COUNT: String = "opt_in_prompt_count"
        const val KEY_LAST_PROMPT_AT: String = "opt_in_last_prompt_at"
    }
}
