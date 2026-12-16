package com.pixelpals.app.feature.store.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillingPolicyTest {
    @Test
    fun watchdogResolvesSuccessOnlyWhenPurchaseIsAlreadyGrantedAndSettled() {
        assertEquals(
            PurchaseResult.Success,
            BillingPolicy.resultForWatchdog(PurchaseOutcome(eligible = true, newlyGranted = 1)),
        )
    }

    @Test
    fun watchdogNeverFailsASlowPurchaseAndKeepsPendingWhenNotConfirmed() {
        assertEquals(PurchaseResult.Pending, BillingPolicy.resultForWatchdog(null))
        assertEquals(
            PurchaseResult.Pending,
            BillingPolicy.resultForWatchdog(PurchaseOutcome(eligible = false, pending = true)),
        )
    }

    @Test
    fun acknowledgeFailureIsNeverReportedAsSuccess() {
        val ackFailed = PurchaseOutcome(eligible = true, newlyGranted = 1, settlementFailed = true)
        assertEquals(PurchaseResult.Pending, BillingPolicy.resultForPurchaseUpdate(ackFailed))
        assertEquals(PurchaseResult.Pending, BillingPolicy.resultForWatchdog(ackFailed))
    }

    @Test
    fun consumeFailureIsNeverReportedAsSuccess() {
        val consumeFailed = PurchaseOutcome(eligible = true, newlyGranted = 1, settlementFailed = true)
        assertTrue(BillingPolicy.resultForPurchaseUpdate(consumeFailed) != PurchaseResult.Success)
        assertEquals(PurchaseResult.Pending, BillingPolicy.resultForPurchaseUpdate(consumeFailed))
    }

    @Test
    fun pendingPurchaseUpdateIsReportedAsPending() {
        val pending = PurchaseOutcome(eligible = false, pending = true)
        assertEquals(PurchaseResult.Pending, BillingPolicy.resultForPurchaseUpdate(pending))
    }

    @Test
    fun signatureRejectionFailsClosed() {
        val rejected = PurchaseOutcome(eligible = false, signatureRejected = true)
        assertEquals(
            PurchaseResult.Failure(BillingPolicy.SIGNATURE_FAILURE_MESSAGE),
            BillingPolicy.resultForPurchaseUpdate(rejected),
        )
        assertEquals(
            PurchaseResult.Failure(BillingPolicy.SIGNATURE_FAILURE_MESSAGE),
            BillingPolicy.resultForWatchdog(rejected),
        )
    }

    @Test
    fun ineligiblePurchaseFails() {
        assertEquals(
            PurchaseResult.Failure(BillingPolicy.INVALID_PRODUCT_MESSAGE),
            BillingPolicy.resultForPurchaseUpdate(PurchaseOutcome(eligible = false)),
        )
    }

    @Test
    fun emptyQueriedEntitlementsNeverTriggerRevocation() {
        assertFalse(BillingPolicy.shouldReconcileEntitlements(emptySet()))
        assertTrue(BillingPolicy.shouldReconcileEntitlements(setOf("pet_taro_premium")))
    }

    @Test
    fun restoreOutcomeReportsPendingBeforeRestoredOrEmpty() {
        assertEquals(RestoreResult.Pending, BillingPolicy.restoreResult(2, hasPendingPurchases = true))
        assertEquals(RestoreResult.Restored(2), BillingPolicy.restoreResult(2, hasPendingPurchases = false))
        assertEquals(RestoreResult.Pending, BillingPolicy.restoreResult(0, hasPendingPurchases = true))
        assertEquals(RestoreResult.NothingToRestore, BillingPolicy.restoreResult(0, hasPendingPurchases = false))
    }
}
