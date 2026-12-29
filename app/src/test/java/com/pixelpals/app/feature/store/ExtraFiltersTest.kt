package com.pixelpals.app.feature.store

import com.pixelpals.app.data.catalog.CosmeticEquipment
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

    @Test fun bothSlotsAreIndependentForEverySpeciesAndAge() {
        val tint = catalog[0]
        val aura = catalog[2]
        val both = CosmeticEquipment().equip(tint).equip(aura)
        assertEquals(both, CosmeticEquipment().equip(aura).equip(tint))
        assertEquals(CosmeticEquipment(animated = aura), both.remove(tint.id))
        assertEquals(CosmeticEquipment(tint = tint), both.remove(aura.id))
        assertEquals(both, both.remove("stale"))
        assertEquals(both, both.visible(false))
        assertEquals(CosmeticEquipment(animated = aura), both.visible(true))
        for (pet in PetType.entries) for (stage in PetStage.entries) for (look in listOf(false, true)) {
            val selected = state.copy(selectedPet = pet, equipment = both, ownedCosmeticIds = setOf("p1", "p3"))
            val rows = ExtraFilters(collection = ExtraCollection.OWNED).rows(selected, stage, wearingLook = look)
                .filterIsInstance<CosmeticCatalogRow.Item>()
            assertEquals(2, rows.size)
            assertTrue(rows.all { it.action == CosmeticAction.EQUIPPED })
            val outfit = ExtraFilters().rows(selected.copy(isInitialLoading = false), stage, wearingLook = look)
                .filterIsInstance<CosmeticCatalogRow.Look>().single()
            assertEquals(aura, outfit.aura)
            assertEquals(look, rows.single { it.cosmetic == tint }.pausedByLook)
            assertEquals(both.visible(look), rows.single { it.cosmetic == aura }.preview)
        }
    }

    @Test fun replacingTheAnimatedSlotPreservesTintAndOwnershipOfLegacyItems() {
        val paired = CosmeticEquipment(tint = catalog[0], animated = catalog[1])
        assertEquals(CosmeticEquipment(), paired.visible(true))
        val next = paired.equip(catalog[2])
        assertEquals(catalog[0], next.tint)
        assertEquals(catalog[2], next.animated)
        assertEquals(next, next.remove(catalog[1].id))
        assertEquals(paired, next.equip(catalog[1]))
    }

    @Test fun eachLookBelongsToBothAgesAndRespectsEachCollection() {
        assertEquals(12, PetLook.entries.size)
        assertEquals(PetType.entries.toSet(), PetLook.entries.map { it.pet }.toSet())
        assertEquals(200, PetLook.EXPLORER.price)
        assertEquals(200, PetLook.COQUETTE.price)
        val filter = ExtraFilters(ExtraType.LOOK, ExtraCollection.AFFORDABLE)
        for (look in PetLook.entries) for (stage in PetStage.entries) {
            val selected = state.copy(selectedPet = look.pet, isInitialLoading = false, balance = look.price)
            assertTrue(filter.rows(selected.copy(balance = look.price - 1), stage).isEmpty())
            val row = filter.rows(selected, stage).last() as CosmeticCatalogRow.Look
            assertEquals(look.product, row.stableId)
            assertEquals(stage, row.stage)
            assertEquals(CosmeticAction.BUY, row.action)
            val owned = selected.copy(lookOwned = true)
            assertTrue(filter.rows(owned, stage).isEmpty())
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            val equipped = owned.copy(lookEquipped = true, equipment = CosmeticEquipment(tint = catalog[0]))
            assertEquals(CosmeticAction.EQUIPPED, (wardrobe.rows(equipped, stage).last() as CosmeticCatalogRow.Look).action)
            val items = ExtraFilters().rows(equipped, stage).filterIsInstance<CosmeticCatalogRow.Item>()
            assertTrue(items.single { it.cosmetic.id == "a" }.pausedByLook)
            assertFalse(items.single { it.cosmetic.id == "c" }.pausedByLook)
        }
    }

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
        val rows = filter.rows(state.copy(equipment = CosmeticEquipment(tint = catalog[0])), PetStage.BABY)
        val item = rows.filterIsInstance<CosmeticCatalogRow.Item>().single()
        assertEquals(CosmeticAction.EQUIPPED, item.action)
        assertEquals(PetStage.BABY, item.stage)
        assertEquals(listOf("header_TINT", "a"), rows.map { it.stableId })
    }

    @Test fun remainingOutfitsHaveIndependentEntitlementsAndOnePriceAcrossStages() {
        val filter = ExtraFilters(ExtraType.LOOK, ExtraCollection.AFFORDABLE)
        val products = mapOf(
            PetType.ANGEL to "look_angel_mensajero",
            PetType.DIABLILLO to "look_diablillo_pirata",
            PetType.YUKI to "look_yuki_aviador",
            PetType.MENTA to "look_menta_princesa",
            PetType.TELA to "look_tela_costurera",
        )
        assertEquals(PetLook.entries.size, PetLook.entries.distinctBy { it.product }.size)
        for ((pet, product) in products) for (stage in PetStage.entries) {
            val selected = state.copy(selectedPet = pet, balance = 250, isInitialLoading = false)
            assertEquals(250, PetLook.forPet(pet)?.price)
            assertTrue(filter.rows(selected.copy(balance = 249), stage).isEmpty())
            val item = filter.rows(selected, stage).filterIsInstance<CosmeticCatalogRow.Look>().single()
            assertEquals(product, item.stableId)
            assertEquals(stage, item.stage)
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            val owned = selected.copy(balance = 0, lookOwned = true)
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            assertTrue(filter.rows(owned, stage).isEmpty())
        }
    }

    @Test fun retiredPropsAreOnlyVisibleToTheirOwnersInMyExtras() {
        val rich = state.copy(balance = 500)
        val owned = ExtraFilters(collection = ExtraCollection.OWNED)
        val legacy = owned.copy(type = ExtraType.FLOAT)
        for (stage in PetStage.entries) {
            assertFalse(ExtraType.FLOAT in owned.types(rich))
            assertTrue(legacy.rows(rich, stage).isEmpty())
            val entitled = rich.copy(ownedCosmeticIds = setOf("p2"))
            assertTrue(ExtraType.FLOAT in owned.types(entitled))
            for (filter in listOf(ExtraFilters(), ExtraFilters(collection = ExtraCollection.AFFORDABLE))) {
                assertFalse(filter.rows(rich, stage).any { it.stableId == "b" })
                assertFalse(filter.rows(entitled, stage).any { it.stableId == "b" })
            }
            assertEquals(CosmeticAction.EQUIP, (legacy.rows(entitled, stage).last() as CosmeticCatalogRow.Item).action)
            val equipped = rich.copy(equipment = CosmeticEquipment(animated = catalog[1]))
            assertEquals(CosmeticAction.EQUIPPED, (legacy.rows(equipped, stage).last() as CosmeticCatalogRow.Item).action)
        }
    }

    @Test fun aPassDoesNotGrantOwnershipAndOnlyAurasRemainCompatible() {
        for (look in PetLook.entries) for (stage in PetStage.entries) {
            val current = state.copy(selectedPet = look.pet, isInitialLoading = false)
            val rows = ExtraFilters().rows(current, stage, wearingLook = true)
            val lookRow = rows.first() as CosmeticCatalogRow.Look
            assertTrue(lookRow.temporary)
            assertEquals(CosmeticAction.BUY, lookRow.action)
            val items = rows.filterIsInstance<CosmeticCatalogRow.Item>()
            assertTrue(items.single { it.cosmetic.id == "a" }.pausedByLook)
            assertFalse(items.single { it.cosmetic.id == "c" }.pausedByLook)
            assertFalse(ExtraFilters(collection = ExtraCollection.OWNED).rows(current, stage, wearingLook = true)
                .any { it is CosmeticCatalogRow.Look })
        }
    }
}
