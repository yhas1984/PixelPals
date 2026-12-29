package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.DecorationInventoryEntity
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class StoreDecorationTest {
    @Test fun eachRoomKeepsItsOwnPlacementAndSharesTheInventory() {
        val world = CompanionWorld(placements = listOf(HomeDecorationEntity("corgi", "fern", 1, 1)),
            inventory = listOf(DecorationInventoryEntity("fern", 0L)))
        for (pet in PetType.entries) for (stage in PetStage.entries) {
            val scene = StoreRoomArt(pet, stage, HomeEnvironment.COZY)
            val rows = StoreDecoration.rows(world, scene, null)
            assertEquals(DecorationCatalog.all, rows.map { it.item })
            assertEquals(1, rows.count { it.featured })
            assertEquals(pet == PetType.CORGI, rows.single { it.item.id == "fern" }.placed)
            assertFalse(rows.single { it.item.id == "fern" }.forSale)
            assertTrue(rows.filter { it.item.price == 0 }.none { it.forSale })
            assertTrue(rows.single { it.item.id == "moss_bed" }.forSale)
            val categories = DecorationKind.entries.flatMap { kind ->
                StoreDecoration.rows(world, scene, kind).also { subset ->
                    assertTrue(subset.first().featured)
                    assertTrue(subset.all { it.item.kind == kind && !it.group })
                }
            }
            assertEquals(rows.map { it.item.id }.sorted(), categories.map { it.item.id }.sorted())
        }
    }
}
