package com.pixelpals.app.notifications

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.CareReminderState
import com.pixelpals.app.core.care.CareReminderType
import com.pixelpals.app.database.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Persistencia del snooze (L8): un envío registrado consume la ventana de
 * «Más tarde» y un snooze caducado puede consumirse sin tocar el historial.
 */
@RunWith(AndroidJUnit4::class)
class PetCareNotificationStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database: AppDatabase = AppDatabase.getDatabase(context)
    private val store = PetCareNotificationStore(context)

    @Before
    fun setUp() = runBlocking {
        database.clearAllTables()
    }

    @After
    fun tearDown() = runBlocking {
        database.clearAllTables()
    }

    @Test
    fun recordSentClearsSnoozeWindow() = runBlocking {
        store.snooze("corgi", 123_456L)
        assertEquals(123_456L, store.getState("corgi").snoozedUntil)

        store.recordSent("corgi", CareReminderType.SATIETY, 1_000L, "2027-01-15")

        val state: CareReminderState = store.getState("corgi")
        assertEquals(0L, state.snoozedUntil)
        assertEquals(CareReminderType.SATIETY, state.lastType)
        assertEquals(1_000L, state.lastSentAt)
        assertEquals("2027-01-15", state.sentDay)
        assertEquals(1, state.sentCount)
    }

    @Test
    fun recordSentCountsSecondDeliveryOnSameDayWithoutKeepingSnooze() = runBlocking {
        store.recordSent("corgi", CareReminderType.SATIETY, 1_000L, "2027-01-15")
        store.snooze("corgi", 8_200_000L)

        store.recordSent("corgi", CareReminderType.SATIETY, 8_200_000L, "2027-01-15")

        val state: CareReminderState = store.getState("corgi")
        assertEquals(2, state.sentCount)
        assertEquals(0L, state.snoozedUntil)
        assertEquals(8_200_000L, state.lastSentAt)
    }

    @Test
    fun clearSnoozeKeepsHistoryAndIsIdempotent() = runBlocking {
        store.recordSent("corgi", CareReminderType.ENERGY, 1_000L, "2027-01-15")
        store.snooze("corgi", 8_200_000L)

        store.clearSnooze("corgi")
        store.clearSnooze("corgi")

        val state: CareReminderState = store.getState("corgi")
        assertEquals(0L, state.snoozedUntil)
        assertEquals(CareReminderType.ENERGY, state.lastType)
        assertEquals(1, state.sentCount)
        assertEquals(0L, store.getState("taro").snoozedUntil)
    }
}
