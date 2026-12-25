package com.pixelpals.app.feature.store

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.domain.PetType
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

    @Test fun eachLookBelongsToBothAgesAndRespectsEachCollection() {
        val filter = ExtraFilters(ExtraType.LOOK, ExtraCollection.AFFORDABLE)
        for (look in com.pixelpals.app.core.visuals.PetLook.entries) for (stage in PetStage.entries) {
            val selected = state.copy(selectedPet = look.pet, isInitialLoading = false, balance = look.price)
            assertTrue(filter.rows(selected.copy(balance = look.price - 1), stage).isEmpty())
            assertTrue(filter.rows(selected.copy(selectedPet = PetType.PATITO), stage).isEmpty())
            val row = filter.rows(selected, stage).last() as CosmeticCatalogRow.Look
            assertEquals(look.product, row.stableId)
            assertEquals(stage, row.stage)
            assertEquals(CosmeticAction.BUY, row.action)
            val owned = selected.copy(lookOwned = true)
            assertTrue(filter.rows(owned, stage).isEmpty())
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            val equipped = owned.copy(lookEquipped = true, equippedCosmeticId = "a")
            assertEquals(CosmeticAction.EQUIPPED, (wardrobe.rows(equipped, stage).last() as CosmeticCatalogRow.Look).action)
            val items = ExtraFilters().rows(equipped, stage).filterIsInstance<CosmeticCatalogRow.Item>()
            assertTrue(items.single { it.cosmetic.id == "a" }.pausedByLook)
            assertFalse(items.single { it.cosmetic.id == "c" }.pausedByLook)
        }
    }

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
