package com.pixelpals.app.core.review

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El momento de review persistido se lee sin borrarse, se consume una sola
 * vez y solo se limpia cuando Play confirma el lanzamiento o cuando caduca;
 * un fallo de Play no lo pierde.
 */
@RunWith(AndroidJUnit4::class)
class PendingReviewMomentStoreTest {
    private val eventAt: Long = 1_800_000_000_000L

    @Test
    fun pendingMomentSurvivesPeeksAndIsConsumedOnlyOnce() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = PendingReviewMomentStore(context)
        store.clear()
        try {
            store.record(ReviewMoment.TREASURE_DISCOVERY, "corgi", eventAt)
            val pending = store.peek()
            assertEquals(ReviewMoment.TREASURE_DISCOVERY, pending?.moment)
            assertEquals("corgi", pending?.petId)
            assertEquals(eventAt, pending?.eventAt)
            // Peek no consume: el momento sigue disponible para el siguiente intento.
            assertEquals(pending, store.peek())
            assertEquals(pending, store.consume())
            assertNull(store.peek())
            assertNull(store.consume())
        } finally {
            store.clear()
        }
    }

    @Test
    fun anOlderExpeditionCannotOverwriteNewerCare() {
        val store = PendingReviewMomentStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val now = System.currentTimeMillis()
        store.clear()
        try {
            store.record(ReviewMoment.CARE_COMPLETED, "corgi", now)
            store.record(ReviewMoment.EXPEDITION_REWARD, "lumi", now - 1_000L)
            assertEquals(ReviewMoment.CARE_COMPLETED, store.peek()?.moment)
        } finally {
            store.clear()
        }
    }

    @Test
    fun oldCallbackCannotClearAnotherHostsMoment() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = PendingReviewMomentStore(context)
        val second = PendingReviewMomentStore(context)
        try {
            first.record(ReviewMoment.EVOLUTION, "lumi", eventAt)
            val launched = requireNotNull(first.peek())
            second.record(ReviewMoment.SHARED_RITUAL, "corgi", eventAt + 1)
            first.clearIfSame(launched)
            assertEquals(ReviewMoment.SHARED_RITUAL, first.peek()?.moment)
        } finally {
            first.clear()
        }
    }

    @Test
    fun pendingMomentIsOnlyClearedAfterSuccessOrExpiry() {
        val pending = PendingReviewMomentStore.PendingMoment(ReviewMoment.EXPEDITION_REWARD, "corgi", eventAt)
        assertFalse(PendingReviewMomentPolicy.isExpired(pending, eventAt + TimeUnit.HOURS.toMillis(72)))
        assertTrue(PendingReviewMomentPolicy.isExpired(pending, eventAt + TimeUnit.HOURS.toMillis(73)))
        assertFalse(
            "Un fallo de Play no debe consumir el momento pendiente",
            PendingReviewMomentPolicy.shouldClearOnOutcome(ReviewLaunchOutcome.FAILED, pending, pending),
        )
        assertFalse(
            "El callback no debe borrar un momento más nuevo grabado entretanto",
            PendingReviewMomentPolicy.shouldClearOnOutcome(
                ReviewLaunchOutcome.SUCCEEDED,
                pending,
                pending.copy(eventAt = eventAt + 1_000L),
            ),
        )
        assertFalse(
            "Sin pendiente ya no hay nada que borrar",
            PendingReviewMomentPolicy.shouldClearOnOutcome(ReviewLaunchOutcome.SUCCEEDED, pending, null),
        )
        assertTrue(
            "Solo se consume cuando Play confirma el lanzamiento",
            PendingReviewMomentPolicy.shouldClearOnOutcome(ReviewLaunchOutcome.SUCCEEDED, pending, pending),
        )
    }
}
