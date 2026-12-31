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

    @Test fun onlyThreeFeaturesAppearFirstAndNoItemIsDuplicatedOrLost() {
        val pilot = List(6) { index -> Cosmetic("test-$index", "Test", "", "x$index",
            CosmeticEffect.TrailEffect(CosmeticEffect.Trail.HONEY), 80) }
        val s = state.copy(cosmetics = pilot, ownedCosmeticIds = setOf("x2"))
        for (rotation in 0..5) {
            val filter = ExtraFilters(rotation = rotation)
            val rows = filter.rows(s, PetStage.BABY)
            assertEquals(6, (rows.first() as CosmeticCatalogRow.Header).total + 1)
            assertTrue(rows[4] is CosmeticCatalogRow.Header)
            assertEquals(pilot.toSet(), rows.filterIsInstance<CosmeticCatalogRow.Item>().map { it.cosmetic }.toSet())
            assertEquals(6, rows.filterIsInstance<CosmeticCatalogRow.Item>().size)
            val all = filter.copy(type = ExtraType.NEW).rows(s, PetStage.ADULT)
            assertEquals(5, all.filterIsInstance<CosmeticCatalogRow.Item>().size)
            assertFalse(all.any { it.stableId == "test-2" })
        }
    }

    @Test fun pausingNewSalesNeverRevokesOwnedItemsOrOlderProducts() {
        val policy = com.pixelpals.app.data.catalog.ExtraSales(setOf(com.pixelpals.app.data.catalog.ExtraSales.Family.TRAIL))
        val touch = Cosmetic("touch_bloom", "Petals", "", "cos_touch_bloom", CosmeticEffect.TouchEffect(CosmeticEffect.Touch.BLOOM), 60)
        val trail = Cosmetic("trail_honey", "Honey", "", "cos_trail_honey", CosmeticEffect.TrailEffect(CosmeticEffect.Trail.HONEY), 80)
        assertFalse(policy.offers(touch))
        assertTrue(policy.offers(trail))
        assertFalse(policy.visible(touch, emptySet()))
        assertTrue(policy.visible(touch, setOf(touch.productId)))
        assertFalse(policy.offers(trail.copy(productId = "y")))
        assertTrue(policy.offers(catalog.first()))
        assertFalse(policy.offers(catalog[1]))
    }

    @Test fun newMotionItemsAppearOnceAndShowTheOutfit() {
        val touch = Cosmetic("touch_bloom", "Petals", "", "p5", CosmeticEffect.TouchEffect(CosmeticEffect.Touch.BLOOM), 60)
        val current = state.copy(cosmetics = catalog + touch, balance = 60)
        for (stage in PetStage.entries) for (pet in PetType.entries) {
            val s = current.copy(selectedPet = pet)
            for (type in listOf(ExtraType.NEW, ExtraType.TOUCH, ExtraType.ALL)) {
                val rows = ExtraFilters(type).rows(s, stage, visibleLook = PetLook.forPet(pet))
                val entry = rows.filterIsInstance<CosmeticCatalogRow.Item>().single { it.cosmetic == touch }
                assertFalse(entry.pausedByLook)
                assertEquals(touch, entry.preview.touch)
                assertEquals(CosmeticAction.BUY, entry.action)
            }
            val affordable = ExtraFilters(ExtraType.TOUCH, ExtraCollection.AFFORDABLE)
            assertTrue(affordable.rows(s.copy(balance = 59), stage).isEmpty())
            assertTrue(affordable.rows(s.copy(ownedCosmeticIds = setOf("p5")), stage).isEmpty())
        }
    }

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
            val rows = ExtraFilters(collection = ExtraCollection.OWNED).rows(selected, stage, visibleLook = if (look) PetLook.forPet(pet) else null)
                .filterIsInstance<CosmeticCatalogRow.Item>()
            assertEquals(2, rows.size)
            assertTrue(rows.all { it.action == CosmeticAction.EQUIPPED })
            val outfits = ExtraFilters().rows(selected.copy(isInitialLoading = false), stage, visibleLook = if (look) PetLook.forPet(pet) else null)
                .filterIsInstance<CosmeticCatalogRow.Look>()
            assertEquals(PetLook.allFor(pet), outfits.map { it.look })
            outfits.forEach { assertEquals(aura, it.aura) }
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
        assertEquals(24, PetLook.entries.size)
        assertEquals(listOf(PetLook.SEAMSTRESS, PetLook.CLOCKMAKER), PetLook.allFor(PetType.TELA))
        assertEquals(PetLook.CLOCKMAKER, PetLook.byProduct("look_tela_relojera"))
        assertEquals(330, PetLook.CLOCKMAKER.price)
        assertEquals(listOf(PetLook.PRINCESS, PetLook.SILK_DANCER), PetLook.allFor(PetType.MENTA))
        assertEquals(PetLook.SILK_DANCER, PetLook.byProduct("look_menta_bailarina"))
        assertEquals(320, PetLook.SILK_DANCER.price)
        assertEquals(listOf(PetLook.AVIATOR, PetLook.MOUNTAIN_GUIDE), PetLook.allFor(PetType.YUKI))
        assertEquals(PetLook.MOUNTAIN_GUIDE, PetLook.byProduct("look_yuki_guia"))
        assertEquals(300, PetLook.MOUNTAIN_GUIDE.price)
        assertEquals(listOf(PetLook.PIRATE, PetLook.ROCKSTAR), PetLook.allFor(PetType.DIABLILLO))
        assertEquals(PetLook.ROCKSTAR, PetLook.byProduct("look_diablillo_rock"))
        assertEquals(300, PetLook.ROCKSTAR.price)
        assertEquals(listOf(PetLook.MESSENGER, PetLook.CONDUCTOR), PetLook.allFor(PetType.ANGEL))
        assertEquals(PetLook.CONDUCTOR, PetLook.byProduct("look_angel_director"))
        assertEquals(320, PetLook.CONDUCTOR.price)
        assertEquals(listOf(PetLook.ILLUSIONIST, PetLook.ICE_CREAM), PetLook.allFor(PetType.BLOOP))
        assertEquals(PetLook.ICE_CREAM, PetLook.byProduct("look_bloop_heladero"))
        assertEquals(270, PetLook.ICE_CREAM.price)
        assertEquals(listOf(PetLook.SAILOR, PetLook.RAINCOAT), PetLook.allFor(PetType.PATITO))
        assertEquals(PetLook.SAILOR, PetLook.forPet(PetType.PATITO))
        assertEquals(PetLook.RAINCOAT, PetLook.byProduct("look_patito_de_lluvia"))
        assertEquals(260, PetLook.RAINCOAT.price)
        assertEquals(listOf(PetLook.GARDENER, PetLook.CARTOGRAPHER), PetLook.allFor(PetType.TARO))
        assertEquals(PetLook.GARDENER, PetLook.forPet(PetType.TARO))
        assertEquals(PetLook.CARTOGRAPHER, PetLook.byProduct("look_taro_cartografo"))
        assertEquals(300, PetLook.CARTOGRAPHER.price)
        assertEquals(listOf(PetLook.NINJA, PetLook.RANGER), PetLook.allFor(PetType.MOKI))
        assertEquals(PetLook.NINJA, PetLook.forPet(PetType.MOKI))
        assertEquals(PetLook.RANGER, PetLook.byProduct("look_moki_guardabosques"))
        assertEquals(300, PetLook.RANGER.price)
        assertEquals(listOf(PetLook.ASTRAL, PetLook.DAWN), PetLook.allFor(PetType.LUMI))
        assertEquals(PetLook.ASTRAL, PetLook.forPet(PetType.LUMI))
        assertEquals(PetLook.DAWN, PetLook.byProduct("look_lumi_del_alba"))
        assertEquals(320, PetLook.DAWN.price)
        assertEquals(listOf(PetLook.COQUETTE, PetLook.PAINTER), PetLook.allFor(PetType.GINGER))
        assertEquals(PetLook.COQUETTE, PetLook.forPet(PetType.GINGER))
        assertEquals(PetLook.PAINTER, PetLook.byProduct("look_ginger_pintora"))
        assertEquals(280, PetLook.PAINTER.price)
        assertEquals(listOf(PetLook.EXPLORER, PetLook.FIREFIGHTER), PetLook.allFor(PetType.CORGI))
        assertEquals(250, PetLook.FIREFIGHTER.price)
        assertEquals(PetType.entries.toSet(), PetLook.entries.map { it.pet }.toSet())
        assertEquals(200, PetLook.EXPLORER.price)
        assertEquals(200, PetLook.COQUETTE.price)
        val filter = ExtraFilters(ExtraType.LOOK, ExtraCollection.AFFORDABLE)
        for (look in PetLook.entries) for (stage in PetStage.entries) {
            val selected = state.copy(selectedPet = look.pet, isInitialLoading = false, balance = look.price)
            assertTrue(filter.rows(selected.copy(balance = look.price - 1), stage).none { it.stableId == look.product })
            val row = filter.rows(selected, stage).single { it.stableId == look.product } as CosmeticCatalogRow.Look
            assertEquals(look.product, row.stableId)
            assertEquals(stage, row.stage)
            assertEquals(CosmeticAction.BUY, row.action)
            val owned = selected.copy(ownedLooks = setOf(look))
            assertTrue(filter.rows(owned, stage).none { it.stableId == look.product })
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            val equipped = owned.copy(equippedLook = look, equipment = CosmeticEquipment(tint = catalog[0]))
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
            assertEquals(2, filter.rows(bloop.copy(balance = 270), stage).filterIsInstance<CosmeticCatalogRow.Look>().size)
            assertEquals(1, filter.rows(bloop.copy(balance = 269), stage).filterIsInstance<CosmeticCatalogRow.Look>().size)
            assertTrue(filter.rows(bloop.copy(balance = 249), stage).isEmpty())
            val item = filter.rows(bloop, stage).filterIsInstance<CosmeticCatalogRow.Look>().single()
            assertEquals("look_bloop_ilusionista", item.stableId)
            assertEquals(stage, item.stage)
            assertEquals(CosmeticAction.BUY, item.action)
            val owned = bloop.copy(balance = 0, ownedLooks = setOf(PetLook.ILLUSIONIST))
            assertTrue(filter.rows(owned, stage).isEmpty())
            val wardrobe = filter.copy(collection = ExtraCollection.OWNED)
            assertTrue(wardrobe.rows(bloop, stage).isEmpty())
            assertEquals(CosmeticAction.EQUIP, (wardrobe.rows(owned, stage).last() as CosmeticCatalogRow.Look).action)
            val active = owned.copy(equippedLook = PetLook.ILLUSIONIST)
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
        assertEquals(listOf("reset", "header_TINT", "a"), rows.map { it.stableId })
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
            val owned = selected.copy(balance = 0, ownedLooks = setOf(requireNotNull(PetLook.byProduct(product))))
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
            val rows = ExtraFilters().rows(current, stage, visibleLook = look)
            val lookRow = rows.single { it.stableId == look.product } as CosmeticCatalogRow.Look
            assertEquals(1, rows.filterIsInstance<CosmeticCatalogRow.Look>().count { it.temporary })
            assertTrue(lookRow.temporary)
            assertEquals(CosmeticAction.BUY, lookRow.action)
            val items = rows.filterIsInstance<CosmeticCatalogRow.Item>()
            assertTrue(items.single { it.cosmetic.id == "a" }.pausedByLook)
            assertFalse(items.single { it.cosmetic.id == "c" }.pausedByLook)
            assertFalse(ExtraFilters(collection = ExtraCollection.OWNED).rows(current, stage, visibleLook = look)
                .any { it is CosmeticCatalogRow.Look })
        }
    }
}
