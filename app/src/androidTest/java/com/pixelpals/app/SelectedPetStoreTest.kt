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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectedPetStoreTest {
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
    fun savingPetKeepsOverlayDisabled() {
        store.save(PetType.CORGI)

        assertFalse("Guardar la selección no debe activar el overlay", store.isPetEnabled())
        assertEquals(PetType.CORGI, store.load())
        assertNotNull(store.getSelectedAt())
        assertNull(store.getPetEnabledAt())
    }

    @Test
    fun explicitEnabledStatePersistsIndependentlyFromSelectedPet() {
        store.save(PetType.CORGI)
        store.setPetEnabled(true)

        assertTrue(store.isPetEnabled())
        assertNotNull(store.getPetEnabledAt())

        store.setPetEnabled(false)

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.CORGI, store.load())
        assertNull(store.getPetEnabledAt())
    }

    @Test
    fun savingAnotherPetKeepsExplicitDisabledChoice() {
        store.save(PetType.CORGI)
        store.setPetEnabled(false)

        store.save(PetType.TELA)

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.TELA, store.load())
    }

    @Test
    fun legacySelectedPetWithoutExplicitFlagIsNotEnabledByItself() {
        selectionPrefs().edit().putString("selected_pet", PetType.TELA.name).commit()

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.TELA, store.load())
    }

    @Test
    fun newSelectionStoreStartsDisabled() {
        assertFalse(store.isPetEnabled())
    }
}
