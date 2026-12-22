package com.pixelpals.app.feature.store.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseRequestTrackerTest {
    @Test
    fun expiredWatchdogCannotReleaseANewerCheckout() {
        val tracker = PurchaseRequestTracker()
        val first = requireNotNull(tracker.begin("coins_small") {})
        tracker.take(first.token)
        val second = requireNotNull(tracker.begin("coins_medium") {})
        var releases = 0
        assertFalse(tracker.releaseIfActive(first.token) { releases++ })
        assertEquals(0, releases)
        assertTrue(tracker.releaseIfActive(second.token) { releases++ })
        assertEquals(1, releases)
        assertTrue(tracker.isActive(second.token))
    }

    @Test
    fun blocksASecondLaunchWhileARequestIsActive() {
        val tracker = PurchaseRequestTracker()
        val first = tracker.begin("coins_small") {}
        assertNotNull(first)
        assertNull(tracker.begin("coins_medium") {})
        assertEquals("coins_small", tracker.current()?.productId)
    }

    @Test
    fun watchdogAndUpdateCannotBothResolveTheSameRequest() {
        val tracker = PurchaseRequestTracker()
        val request = requireNotNull(tracker.begin("coins_small") {})
        assertTrue(tracker.isActive(request.token))
        val winner = tracker.take(request.token)
        assertEquals(request.token, winner?.token)
        assertFalse(tracker.isActive(request.token))
        assertNull(tracker.take(request.token))
    }

    @Test
    fun matchingUpdateConsumesOnlyTheRequestForItsProduct() {
        val tracker = PurchaseRequestTracker()
        val request = requireNotNull(tracker.begin("coins_small") {})
        assertNull(tracker.matchAndTake(listOf("coins_medium")))
        assertTrue(tracker.isActive(request.token))
        assertEquals(request.token, tracker.matchAndTake(listOf("coins_medium", "coins_small"))?.token)
        assertNull(tracker.current())
    }

    @Test
    fun latePurchaseAfterPendingResolutionIsNotASecondCallback() {
        val tracker = PurchaseRequestTracker()
        val request = requireNotNull(tracker.begin("coins_small") {})
        // El watchdog agota la espera y resuelve Pending: consume la petición.
        assertEquals(request.token, tracker.take(request.token)?.token)
        // La actualización tardía ya no encaja con ninguna petición activa.
        assertNull(tracker.matchAndTake(listOf("coins_small")))
    }

    @Test
    fun takeCurrentResolvesCancellationAndErrorUpdates() {
        val tracker = PurchaseRequestTracker()
        assertNull(tracker.takeCurrent())
        val request = requireNotNull(tracker.begin("coins_small") {})
        assertEquals(request.token, tracker.takeCurrent()?.token)
        assertNull(tracker.current())
    }
}
