package com.pixelpals.app.feature.store

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.PetLook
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

    @Test fun illusionistHasOneProductForBothAgesAndItsOwnWardrobe() {
        val filter = ExtraFilters(ExtraType.LOOK, ExtraCollection.AFFORDABLE)
        val bloop = state.copy(selectedPet = PetType.BLOOP, balance = 250, isInitialLoading = false)
        assertTrue(filter.rows(bloop.copy(isInitialLoading = true), PetStage.BABY).isEmpty())
        assertSame(PetLook.ILLUSIONIST, PetLook.forPet(PetType.BLOOP))
        assertEquals(250, PetLook.ILLUSIONIST.price)
        assertNotEquals(PetLook.SAILOR.product, PetLook.ILLUSIONIST.product)
        for (stage in PetStage.entries) {
            assertTrue(filter.rows(bloop.copy(balance = 249), stage).isEmpty())
            val item = filter.rows(bloop, stage).filterIsInstance<CosmeticCatalogRow.Look>().single()
            assertEquals("look_bloop_ilusionista", item.stableId)
            assertEquals(stage, item.stage)
            assertEquals(CosmeticAction.BUY, item.action)
            val owned = bloop.copy(balance = 0, lookOwned = true)
            assertTrue(filter.rows(owned, stage).isEmpty())
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            assertTrue(wardrobe.rows(bloop, stage).isEmpty())
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            val active = owned.copy(lookEquipped = true)
            assertEquals(CosmeticAction.EQUIPPED, (wardrobe.rows(active, stage).last() as CosmeticCatalogRow.Look).action)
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
