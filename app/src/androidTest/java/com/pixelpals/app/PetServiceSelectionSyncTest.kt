package com.pixelpals.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.prefs.SelectedPetStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Ramas de [PetService.syncAfterRestore] y [PetService.reconcileEnabledState] que no
 * arrancan el servicio ni dependen del permiso de overlay (servicio parado).
 */
@RunWith(AndroidJUnit4::class)
class PetServiceSelectionSyncTest {
    private lateinit var context: Context
    private lateinit var store: SelectedPetStore
    private var previousRunning: Boolean = false

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        previousRunning = PetService.isRunning
        PetService.isRunning = false
        selectionPrefs().edit().clear().commit()
        store = SelectedPetStore(context)
    }

    @After
    fun tearDown() {
        PetService.isRunning = previousRunning
        selectionPrefs().edit().clear().commit()
    }

    private fun selectionPrefs() = context.getSharedPreferences("pixelpals_selection", Context.MODE_PRIVATE)

    @Test
    fun syncAfterRestoreClearsOrphanEnabledWhenServiceIsNotRunning() {
        store.save(PetType.CORGI)
        store.setPetEnabled(true)

        PetService.syncAfterRestore(context, PetType.TELA)

        assertFalse("Restaurar no debe dejar pet_enabled huérfano", store.isPetEnabled())
        assertEquals("syncAfterRestore no debe cambiar la selección por sí mismo", PetType.CORGI, store.load())
    }

    @Test
    fun reconcileEnabledStateClearsOrphanEnabledWhenServiceIsNotRunning() {
        store.save(PetType.CORGI)
        store.setPetEnabled(true)

        PetService.reconcileEnabledState(context)

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.CORGI, store.load())
    }

    @Test
    fun reconcileEnabledStateKeepsDisabledStateWhenServiceIsNotRunning() {
        store.save(PetType.CORGI)

        PetService.reconcileEnabledState(context)

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.CORGI, store.load())
    }

    @Test
    fun syncAfterRestoreStopsDisabledRunningServiceWithoutEnabling() {
        PetService.isRunning = true
        store.save(PetType.CORGI)
        store.setPetEnabled(false)

        PetService.syncAfterRestore(context, PetType.TELA)

        assertFalse(store.isPetEnabled())
        assertEquals(PetType.CORGI, store.load())
    }
}
