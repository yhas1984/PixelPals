package com.pixelpals.app.notifications

import android.content.Context
import com.pixelpals.app.data.prefs.SelectedPetStore

/**
 * Preferencias de los recordatorios de cuidado.
 *
 * El opt-in es explícito: solo está activo cuando el usuario acepta la oferta
 * posterior al cuidado (ver ReminderOptInPolicy) o enciende el switch de
 * Ajustes. Conceder el permiso de notificaciones por sí solo nunca lo activa.
 *
 * Para no romper a usuarios existentes, [migrateLegacyIfNeeded] se ejecuta una
 * única vez al arrancar la aplicación (ver PixelPalsApplication.onCreate):
 * - Si ya existía una elección (clave `enabled` antes de esta versión), se
 *   conserva y se marca como elección explícita.
 * - Si no había elección pero sí mascota seleccionada y permiso concedido, se
 *   conserva el opt-in heredado y se marca como preferencia asentada (no se
 *   vuelve a ofrecer la oferta).
 * - En una instalación nueva, o si el permiso no está concedido, queda
 *   desactivado. En la instalación nueva NO se marca elección, de modo que la
 *   oferta posterior al cuidado sigue siendo elegible.
 *
 * `enabled` guarda el opt-in efectivo; `user_choice_made` distingue una
 * elección del usuario (aceptar, rechazar, tocar el switch) de un valor por
 * defecto escrito por la migración.
 */
class PetCareReminderPreferences(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * true si el usuario ha aceptado el opt-in (elección explícita o herencia
     * migrada). Sin elección devuelve false.
     */
    fun isOptedIn(): Boolean = hasUserChoice() && prefs.getBoolean(KEY_ENABLED, false)

    /**
     * true solo si el opt-in está activo Y el permiso de notificaciones está
     * concedido. El permiso por sí solo nunca activa los recordatorios.
     *
     * El parámetro por defecto (false) se conserva por compatibilidad; los
     * llamadores deben pasar [PetCareNotificationManager.canNotify] o usar
     * [isOptedIn] cuando quieran mostrar la preferencia en el switch.
     */
    fun isEnabled(permissionGranted: Boolean = false): Boolean = isOptedIn() && permissionGranted

    /**
     * Registra una elección explícita del usuario (switch de Ajustes, aceptar o
     * rechazar la oferta, o denegar el permiso tras pedirlo). A partir de este
     * momento [hasUserChoice] es true y la oferta ya no se vuelve a mostrar.
     */
    fun setEnabled(isEnabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, isEnabled)
            .putBoolean(KEY_USER_CHOICE, true)
            .apply()
    }

    /**
     * true si existe una elección asentada del usuario: elección explícita o
     * opt-in heredado de una versión anterior. Una instalación nueva migrada
     * (enabled=false por defecto) devuelve false para que la oferta post-cuidado
     * siga pudiendo mostrarse. Antes de la migración, la mera presencia de
     * `enabled` se considera elección explícita (usuarios de versiones previas).
     */
    fun hasUserChoice(): Boolean {
        if (prefs.getBoolean(KEY_USER_CHOICE, false)) return true
        return prefs.contains(KEY_ENABLED) && !prefs.getBoolean(KEY_MIGRATED, false)
    }

    /**
     * Migración idempotente de un solo uso (marcador [KEY_MIGRATED]).
     *
     * Debe llamarse desde PixelPalsApplication.onCreate con el permiso real de
     * notificaciones (`PetCareNotificationManager.canNotify(this)`). Después de
     * la primera ejecución no modifica nada, aunque el usuario cambie sus
     * preferencias o el permiso.
     *
     * @return true solo si la migración ha conservado el opt-in de un usuario
     *   heredado (mascota seleccionada + permiso concedido sin elección previa);
     *   false si ya estaba migrado, si había elección, o si es instalación nueva
     *   o sin permiso.
     */
    fun migrateLegacyIfNeeded(context: Context, permissionGranted: Boolean): Boolean {
        if (prefs.getBoolean(KEY_MIGRATED, false)) return false
        val hadExplicitChoice: Boolean = prefs.getBoolean(KEY_USER_CHOICE, false) ||
            prefs.contains(KEY_ENABLED)
        if (hadExplicitChoice) {
            val currentEnabled: Boolean = prefs.getBoolean(KEY_ENABLED, false)
            prefs.edit()
                .putBoolean(KEY_ENABLED, currentEnabled)
                .putBoolean(KEY_USER_CHOICE, true)
                .putBoolean(KEY_MIGRATED, true)
                .apply()
            return false
        }
        val hasSavedPet: Boolean = SelectedPetStore(context.applicationContext).hasSavedSelection()
        val inheritedOptIn: Boolean = hasSavedPet && permissionGranted
        prefs.edit()
            .putBoolean(KEY_ENABLED, inheritedOptIn)
            // La herencia se trata como preferencia asentada para no volver a
            // ofrecer el opt-in a quien ya tenía recordatorios. La instalación
            // nueva (o sin permiso) no marca elección: la oferta sigue viva.
            .putBoolean(KEY_USER_CHOICE, inheritedOptIn)
            .putBoolean(KEY_MIGRATED, true)
            .apply()
        return inheritedOptIn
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
        const val KEY_USER_CHOICE: String = "user_choice_made"
        const val KEY_MIGRATED: String = "legacy_migration_done"
        const val KEY_CARE_MOMENTS: String = "care_moments"
        const val KEY_PROMPT_COUNT: String = "opt_in_prompt_count"
        const val KEY_LAST_PROMPT_AT: String = "opt_in_last_prompt_at"
    }
}
