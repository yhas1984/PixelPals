package com.pixelpals.app.data.prefs

import android.content.Context
import com.pixelpals.app.core.domain.PetType

/**
 * Persiste la mascota seleccionada y el estado de activación del overlay.
 *
 * [save] y [setPetEnabled] son estados independientes: guardar una mascota nunca
 * activa el overlay. [isPetEnabled] lee solo la clave explícita `pet_enabled`
 * (por defecto false); los usuarios heredados que solo tenían `selected_pet` se
 * migran una única vez con [migrateLegacyEnabledIfNeeded].
 */
class SelectedPetStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Guarda la mascota seleccionada sin tocar el estado de activación del overlay. */
    fun save(type: PetType) {
        val previous: String? = prefs.getString(KEY_SELECTED_PET, null)
        prefs.edit().apply {
            putString(KEY_SELECTED_PET, type.name)
            if (previous != type.name) {
                remove(KEY_ATTACHED_PID)
                putLong(KEY_SELECTED_AT, System.currentTimeMillis())
            }
        }.apply()
    }

    fun setPetEnabled(enabled: Boolean) {
        val wasEnabled: Boolean = isPetEnabled()
        prefs.edit().apply {
            putBoolean(KEY_PET_ENABLED, enabled)
            remove(KEY_ATTACHED_PID)
            if (enabled) {
                val now: Long = System.currentTimeMillis()
                putLong(KEY_PET_ENABLED_AT, now)
                if (!wasEnabled) putLong(KEY_SELECTED_AT, now)
            } else {
                remove(KEY_PET_ENABLED_AT)
            }
        }.commit()
    }

    /** Estado explícito de activación del overlay; nunca se infiere de `selected_pet`. */
    fun isPetEnabled(): Boolean = prefs.getBoolean(KEY_PET_ENABLED, false)

    internal fun attachedPid(): Int? = prefs.getInt(KEY_ATTACHED_PID, 0).takeIf { it > 0 }

    /** A manual hide cancels recovery without disabling the existing service. */
    internal fun recordAttachment(visibleByChoice: Boolean) {
        val pid = if (visibleByChoice && isPetEnabled()) android.os.Process.myPid() else null
        if (pid == attachedPid()) return
        prefs.edit().apply {
            if (pid == null) remove(KEY_ATTACHED_PID) else putInt(KEY_ATTACHED_PID, pid)
        }.commit()
    }

    fun getPetEnabledAt(): Long? {
        if (!prefs.contains(KEY_PET_ENABLED_AT)) return null
        return prefs.getLong(KEY_PET_ENABLED_AT, 0L).takeIf { it > 0L }
    }

    fun getSelectedAt(): Long? {
        if (!prefs.contains(KEY_SELECTED_AT)) return null
        return prefs.getLong(KEY_SELECTED_AT, 0L).takeIf { it > 0L }
    }

    fun hasSavedSelection(): Boolean = prefs.getString(KEY_SELECTED_PET, null)?.let { raw ->
        PetType.entries.any { it.name == raw }
    } ?: false

    fun load(default: PetType = PetType.CORGI): PetType {
        val raw = prefs.getString(KEY_SELECTED_PET, null) ?: return default
        return runCatching { PetType.valueOf(raw) }.getOrElse { default }
    }

    companion object {
        private const val PREFS_NAME = "pixelpals_selection"
        private const val KEY_SELECTED_PET = "selected_pet"
        private const val KEY_PET_ENABLED = "pet_enabled"
        private const val KEY_ATTACHED_PID = "desktop_attached_pid"
        private const val KEY_PET_ENABLED_AT = "pet_enabled_at"
        private const val KEY_SELECTED_AT = "selected_at"
        private const val KEY_LEGACY_ENABLED_MIGRATED = "legacy_enabled_migrated"

        /**
         * Migra una única vez el fallback legacy de [isPetEnabled] (antes: existir
         * `selected_pet` implicaba mascota activa).
         *
         * - Si el marcador `legacy_enabled_migrated` ya está en las prefs, no hace nada.
         * - Usuario heredado (sin elección explícita de `pet_enabled` y con una selección
         *   válida en `selected_pet`): activa el overlay conservando su estado anterior.
         * - Instalación nueva (sin `selected_pet`): deja `pet_enabled` desactivado.
         * - Si ya existe una elección explícita de `pet_enabled` (true o false), se respeta.
         *
         * Escribe el marcador en las mismas prefs, por lo que es idempotente y segura de
         * invocar en cada arranque del proceso (`PixelPalsApplication.onCreate`). No debe
         * usarse para reconciliar con el servicio: para eso está
         * `PetService.reconcileEnabledState`, que no puede llamarse desde Application.
         *
         * @return true si en esta llamada se activó la mascota heredada; false si no hubo
         * cambios (ya migrado, elección explícita o instalación nueva).
         */
        fun migrateLegacyEnabledIfNeeded(context: Context): Boolean {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_LEGACY_ENABLED_MIGRATED, false)) return false
            val hasExplicitEnabledChoice: Boolean = prefs.contains(KEY_PET_ENABLED)
            val legacySelection: String? = prefs.getString(KEY_SELECTED_PET, null)
            val hasValidLegacySelection: Boolean = legacySelection != null &&
                PetType.entries.any { it.name == legacySelection }
            val migratedToEnabled: Boolean = !hasExplicitEnabledChoice && hasValidLegacySelection
            val editor = prefs.edit()
            if (migratedToEnabled) {
                val now: Long = System.currentTimeMillis()
                editor.putBoolean(KEY_PET_ENABLED, true)
                editor.putLong(KEY_PET_ENABLED_AT, now)
                if (!prefs.contains(KEY_SELECTED_AT)) editor.putLong(KEY_SELECTED_AT, now)
            }
            editor.putBoolean(KEY_LEGACY_ENABLED_MIGRATED, true)
            editor.commit()
            return migratedToEnabled
        }
    }
}
