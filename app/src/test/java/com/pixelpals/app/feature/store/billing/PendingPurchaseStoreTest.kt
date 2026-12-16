package com.pixelpals.app.feature.store.billing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingPurchaseStoreTest {
    @Test
    fun codecRoundTripsPendingRecords() {
        val records: Map<String, PendingPurchaseRecord> = mapOf(
            "token-a" to PendingPurchaseRecord(
                purchaseToken = "token-a",
                productIds = listOf("coins_small"),
                reason = PendingPurchaseReason.PLAY_PENDING,
                updatedAtMillis = 1_000L,
            ),
            "token-b" to PendingPurchaseRecord(
                purchaseToken = "token-b",
                productIds = listOf("pet_taro_premium", "coins_small"),
                reason = PendingPurchaseReason.SETTLEMENT_PENDING,
                updatedAtMillis = 2_000L,
            ),
        )
        val decoded = PendingPurchaseCodec.decode(PendingPurchaseCodec.encode(records))
        assertEquals(records, decoded)
    }

    @Test
    fun emptyAndMalformedPayloadsDecodeSafely() {
        assertTrue(PendingPurchaseCodec.decode(null).isEmpty())
        assertTrue(PendingPurchaseCodec.decode("").isEmpty())
        assertTrue(PendingPurchaseCodec.decode("not-json").isEmpty())
        assertTrue(PendingPurchaseCodec.decode("[]").isEmpty())
    }

    @Test
    fun invalidEntriesAreDroppedAndUnknownReasonDefaultsToPlayPending() {
        val raw = """[{"token":"","products":["coins_small"],"reason":"PLAY_PENDING"},{"token":"token-c","products":[],"reason":"PLAY_PENDING"},{"token":"token-d","products":["coins_medium"],"reason":"SOMETHING_ELSE","updatedAt":7}]"""
        val decoded = PendingPurchaseCodec.decode(raw)
        assertEquals(setOf("token-d"), decoded.keys)
        assertEquals(PendingPurchaseReason.PLAY_PENDING, decoded.getValue("token-d").reason)
        assertEquals(listOf("coins_medium"), decoded.getValue("token-d").productIds)
    }
}
