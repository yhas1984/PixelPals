package com.pixelpals.app.data.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonetizationCatalogTest {

    @Test
    fun onlyGigaIncludesTheAdvertisedFivePercentBonus() {
        assertEquals(listOf(100, 350, 1_000, 2_500 * 105 / 100), CoinProduct.CATALOG.map { it.coinAmount })
    }

    // Precios de Play Console (EUR) verificados el 2026-12-14.
    private val priceEurByProductId = mapOf(
        "coins_small" to 1.19,
        "coins_medium" to 3.59,
        "coins_large" to 8.49,
        "coins_mega" to 17.99,
    )

    @Test
    fun bestValueFlagMarksPackWithMostCoinsPerEuro() {
        val flagged = CoinProduct.CATALOG.filter { it.bestValueFlag }
        assertEquals(1, flagged.size)

        val bestByRatio = CoinProduct.CATALOG.maxByOrNull { product ->
            product.coinAmount / priceEurByProductId.getValue(product.productId)
        }
        assertEquals(bestByRatio?.productId, flagged.single().productId)
    }

    @Test
    fun everyPackHasKnownPlayPriceAndPositiveCoins() {
        CoinProduct.CATALOG.forEach { product ->
            assertTrue(product.productId in priceEurByProductId)
            assertTrue(product.coinAmount > 0)
        }
    }
}
