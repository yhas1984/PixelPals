package com.pixelpals.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migración única del fallback legacy de `SelectedPetStore.isPetEnabled`.
 *
 * Antes existir `selected_pet` implicaba mascota activa; ahora `pet_enabled` es explícito.
 */
@RunWith(AndroidJUnit4::class)
class SelectedPetStoreLegacyTest {
    private lateinit var context: Context
    private lateinit var store: SelectedPetStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        selectionPrefs().edit().clear().commit()
        store = SelectedPetStore(context)
    }

    @After
    fun tearDown() {
        selectionPrefs().edit().clear().commit()
    }

    private fun selectionPrefs() = context.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE)

    @Test
    fun legacyUserWithSelectedPetIsMigratedToEnabledOnce() {
        selectionPrefs().edit().putString("selected_pet", PetType.MOKI.name).commit()

        val migrated: Boolean = SelectedPetStore.migrateLegacyEnabledIfNeeded(context)

        assertTrue("Un usuario heredado con selected_pet debe quedar activado", migrated)
        assertTrue(store.isPetEnabled())
        assertNotNull(store.getPetEnabledAt())
        assertNotNull(store.getSelectedAt())
        assertEquals(PetType.MOKI, store.load())
    }

    @Test
    fun migrationIsIdempotentAndDoesNotReenableAfterStopping() {
        selectionPrefs().edit().putString("selected_pet", PetType.MOKI.name).commit()
        assertTrue(SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        store.setPetEnabled(false)

        assertFalse("La migración no debe repetirse", SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertFalse(store.isPetEnabled())
        assertEquals(PetType.MOKI, store.load())
    }

    @Test
    fun freshInstallWithoutSelectedPetStaysDisabled() {
        assertFalse(SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertFalse(store.isPetEnabled())

        store.save(PetType.CORGI)
        assertFalse("El marcador evita activar una adopción posterior", SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertFalse(store.isPetEnabled())
    }

    @Test
    fun explicitDisabledChoiceIsRespectedByMigration() {
        selectionPrefs().edit()
            .putString("selected_pet", PetType.TELA.name)
            .putBoolean("pet_enabled", false)
            .commit()

        val migrated: Boolean = SelectedPetStore.migrateLegacyEnabledIfNeeded(context)

        assertFalse(migrated)
        assertFalse(store.isPetEnabled())
        assertEquals(PetType.TELA, store.load())
    }

    @Test
    fun explicitEnabledChoiceIsKeptAndNotReportedAsMigration() {
        selectionPrefs().edit()
            .putString("selected_pet", PetType.TELA.name)
            .putBoolean("pet_enabled", true)
            .putLong("pet_enabled_at", 123_456L)
            .commit()

        assertFalse(SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertTrue(store.isPetEnabled())
        assertEquals(123_456L, store.getPetEnabledAt())
    }

    @Test
    fun invalidLegacySelectionIsNotEnabled() {
        selectionPrefs().edit().putString("selected_pet", "NOT_A_PET").commit()

        assertFalse(SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertFalse(store.isPetEnabled())
    }

    @Test
    fun migrationKeepsLegacySelectedAtWhenPresent() {
        selectionPrefs().edit()
            .putString("selected_pet", PetType.GINGER.name)
            .putLong("selected_at", 5_000L)
            .commit()

        assertTrue(SelectedPetStore.migrateLegacyEnabledIfNeeded(context))
        assertEquals(5_000L, store.getSelectedAt())
    }

}
