package com.pixelpals.app.feature.store

import com.pixelpals.app.data.catalog.CoinProduct
import com.pixelpals.app.status.DailyTask
import org.junit.Assert.*
import org.junit.Test

class CoinSectionsPolicyTest {
    @Test fun progressComesFromTheFiveTasksRegardlessOfWalletAndOrder() {
        val tasks = listOf(8, 14, 14, 12, 10).mapIndexed { index, amount ->
            DailyTask(index.toString(), "", "", amount, completed = index < 2)
        }
        val progress = DailyProgress(tasks.reversed())
        assertEquals(22, progress.earned)
        assertEquals(58, progress.total)
        assertEquals(36, progress.remaining)
        assertEquals(0, DailyProgress(tasks.map { it.copy(completed = true) }).remaining)
        assertEquals(0, DailyProgress(tasks.map { it.copy(completed = false) }).earned)
    }

    @Test fun missingOrBlankPricesAllowRetryWithoutBlockingAvailableProducts() {
        val catalog = CoinProduct.CATALOG.associate { it.productId to "price" }
        val first = catalog.keys.first()
        assertFalse(CoinCatalogState.Available(catalog).needsRetry())
        assertTrue(CoinCatalogState.Available(catalog - first).needsRetry())
        assertTrue(CoinCatalogState.Available(catalog + (first to " ")).needsRetry())
        assertTrue(CoinCatalogState.Unavailable("offline").needsRetry())
        assertFalse(CoinCatalogState.Loading.needsRetry())
        assertFalse(CoinCatalogState.NotRequested.needsRetry())
    }
}
