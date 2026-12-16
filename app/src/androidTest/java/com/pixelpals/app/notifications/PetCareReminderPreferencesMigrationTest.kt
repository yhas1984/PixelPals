package com.pixelpals.app.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Preferencias de recordatorios (L8): opt-in explícito y migración heredada.
 * Usa SharedPreferences reales del proceso de test; limpia antes y después.
 */
@RunWith(AndroidJUnit4::class)
class PetCareReminderPreferencesMigrationTest {
    private lateinit var context: Context
    private lateinit var preferences: PetCareReminderPreferences
    private lateinit var selectedPetStore: SelectedPetStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clearPreferences()
        preferences = PetCareReminderPreferences(context)
        selectedPetStore = SelectedPetStore(context)
    }

    @After
    fun tearDown() {
        clearPreferences()
    }

    @Test
    fun withoutChoiceRemindersAreNotOptedInEvenWithPermission() {
        assertFalse(preferences.hasUserChoice())
        assertFalse(preferences.isOptedIn())
        assertFalse(preferences.isEnabled(permissionGranted = false))
        assertFalse(preferences.isEnabled(permissionGranted = true))
    }

    @Test
    fun migrateLegacyWithSavedPetAndPermissionKeepsOptIn() {
        selectedPetStore.save(PetType.CORGI)

        val migrated: Boolean = preferences.migrateLegacyIfNeeded(context, permissionGranted = true)

        assertTrue(migrated)
        assertTrue(preferences.isOptedIn())
        assertTrue(preferences.isEnabled(permissionGranted = true))
        assertFalse(preferences.isEnabled(permissionGranted = false))
        assertTrue(preferences.hasUserChoice())
        // Idempotente: una segunda pasada no cambia el opt-in aunque el permiso cambie.
        assertFalse(preferences.migrateLegacyIfNeeded(context, permissionGranted = false))
        assertTrue(preferences.isOptedIn())
    }

    @Test
    fun migrateNewInstallStaysDisabledAndKeepsOfferEligible() {
        assertFalse(selectedPetStore.hasSavedSelection())

        val migrated: Boolean = preferences.migrateLegacyIfNeeded(context, permissionGranted = true)

        assertFalse(migrated)
        assertFalse(preferences.isOptedIn())
        assertFalse(preferences.isEnabled(permissionGranted = true))
        // La migración de instalación nueva no es una elección del usuario:
        // la oferta posterior al cuidado sigue siendo elegible.
        assertFalse(preferences.hasUserChoice())
        assertFalse(preferences.migrateLegacyIfNeeded(context, permissionGranted = true))
    }

    @Test
    fun migrateWithSavedPetAndDeniedPermissionDoesNotOptIn() {
        selectedPetStore.save(PetType.TARO)

        val migrated: Boolean = preferences.migrateLegacyIfNeeded(context, permissionGranted = false)

        assertFalse(migrated)
        assertFalse(preferences.isOptedIn())
        assertFalse(preferences.isEnabled(permissionGranted = false))
        assertFalse(preferences.isEnabled(permissionGranted = true))
        assertFalse(preferences.hasUserChoice())
        // El marcador ya está guardado: conceder el permiso después no activa nada solo.
        assertFalse(preferences.migrateLegacyIfNeeded(context, permissionGranted = true))
        assertFalse(preferences.isOptedIn())
    }

    @Test
    fun migratePreservesPreviousExplicitChoice() {
        selectedPetStore.save(PetType.CORGI)
        // Estado previo a esta versión: el usuario había tocado el switch (apagado).
        rawPreferences().edit().putBoolean(KEY_ENABLED, false).commit()

        val migrated: Boolean = preferences.migrateLegacyIfNeeded(context, permissionGranted = true)

        assertFalse(migrated)
        assertFalse(preferences.isOptedIn())
        assertTrue(preferences.hasUserChoice())
        assertFalse(preferences.migrateLegacyIfNeeded(context, permissionGranted = true))
        assertFalse(preferences.isOptedIn())
    }

    @Test
    fun explicitSetEnabledRecordsChoiceAndRespectsPermission() {
        preferences.setEnabled(true)

        assertTrue(preferences.isOptedIn())
        assertTrue(preferences.hasUserChoice())
        assertTrue(preferences.isEnabled(permissionGranted = true))
        assertFalse(preferences.isEnabled(permissionGranted = false))

        preferences.setEnabled(false)

        assertFalse(preferences.isOptedIn())
        assertTrue(preferences.hasUserChoice())
        assertFalse(preferences.isEnabled(permissionGranted = true))
    }

    @Test
    fun migrationDoesNotOverrideLaterUserChoice() {
        selectedPetStore.save(PetType.CORGI)
        assertTrue(preferences.migrateLegacyIfNeeded(context, permissionGranted = true))
        preferences.setEnabled(false)

        assertFalse(preferences.migrateLegacyIfNeeded(context, permissionGranted = true))
        assertFalse(preferences.isOptedIn())
        assertTrue(preferences.hasUserChoice())

        // Instalación nueva: tras la migración el usuario acepta la oferta.
        clearPreferences()
        val fresh = PetCareReminderPreferences(context)
        assertFalse(fresh.migrateLegacyIfNeeded(context, permissionGranted = false))
        fresh.setEnabled(true)
        assertFalse(fresh.migrateLegacyIfNeeded(context, permissionGranted = false))
        assertTrue(fresh.isOptedIn())
        assertTrue(fresh.hasUserChoice())
    }

    private fun rawPreferences() =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun clearPreferences() {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(SELECTION_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private companion object {
        const val PREFS_NAME: String = "pixelpals_care_reminders"
        const val SELECTION_PREFS_NAME: String = "pixelpals_selection"
        const val KEY_ENABLED: String = "enabled"
    }
}
