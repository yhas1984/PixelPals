package com.pixelpals.app.feature.store

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect
import org.junit.Assert.*
import org.junit.Test

class ExtraFiltersTest {
    private val catalog = listOf(
        Cosmetic("a", "a", "", "p1", CosmeticEffect.TintEffect(), 40),
        Cosmetic("b", "b", "", "p2", CosmeticEffect.FloatEffect("+"), 60),
        Cosmetic("c", "c", "", "p3", CosmeticEffect.AuraEffect("*"), 40),
        Cosmetic("d", "d", "", "p4", CosmeticEffect.AuraEffect("*"), null),
    )
    private val state = StoreUiState(cosmetics = catalog, balance = 40, ownedCosmeticIds = setOf("p1"))

    @Test fun priceBoundaryAndCategoriesIntersectWithoutEmptyHeaders() {
        val filter = ExtraFilters(ExtraType.AURA, ExtraCollection.AFFORDABLE)
        assertEquals(listOf("header_AURA", "c"), filter.rows(state, PetStage.BABY).map { it.stableId })
        assertTrue(filter.rows(state.copy(balance = 39), PetStage.ADULT).isEmpty())
        assertEquals(listOf("c"), filter.copy(type = ExtraType.ALL).rows(state, PetStage.ADULT)
            .filterIsInstance<CosmeticCatalogRow.Item>().map { it.stableId })
    }

    @Test fun ownedUsesProductsButEquippedUsesTheItemAndStage() {
        val filter = ExtraFilters(collection = ExtraCollection.OWNED)
        val rows = filter.rows(state.copy(equippedCosmeticId = "a"), PetStage.BABY)
        val item = rows.filterIsInstance<CosmeticCatalogRow.Item>().single()
        assertEquals(CosmeticAction.EQUIPPED, item.action)
        assertEquals(PetStage.BABY, item.stage)
        assertEquals(listOf("header_TINT", "a"), rows.map { it.stableId })
    }
}
