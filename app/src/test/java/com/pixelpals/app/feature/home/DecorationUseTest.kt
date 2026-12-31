package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.*
import org.junit.Test

class DecorationUseTest {
    @Test fun previousItemsKeepTheirCareAndDesktopScope() {
        for (item in DecorationCatalog.all) {
            assertEquals(item.kind != DecorationKind.DISPLAY, DecorationCatalog.desktop(item.id) != null)
            assertEquals(item.kind == DecorationKind.TOY, item.use.roomPlay)
            assertEquals(when (item.kind) {
                DecorationKind.TOY -> CareSceneAction.PLAY
                DecorationKind.BED -> CareSceneAction.REST
                DecorationKind.BOWL -> CareSceneAction.FEED
                else -> null
            }, item.action)
        }
    }

    @Test fun decorativePlayDoesNotImplyCareOrDesktopEligibility() {
        val template = checkNotNull(DecorationCatalog.find("ball"))
        val theatre = template.copy(id = "toy_stage", use = DecorationUse.PLAY_HOME, price = 200)
        val top = template.copy(id = "toy_spinner", use = DecorationUse.PLAY_BOTH, price = 130)
        for (item in listOf(theatre, top)) {
            assertTrue(item.use.roomPlay)
            assertFalse(item.isCareToy)
            assertNull(item.action)
            assertNull(DecorationCatalog.find(item.id))
        }
        assertFalse(theatre.use.desktop)
        assertTrue(top.use.desktop)
    }

    @Test fun emptyOrRepeatedCellsDoNotCountAsFull() {
        val room = List(15) { i -> HomeDecorationEntity("corgi", "test-$i", i % 5, i / 5) }
        assertTrue(HomeGrid.full(room.shuffled(kotlin.random.Random(4))))
        assertFalse(HomeGrid.full(room.take(14)))
        assertFalse(HomeGrid.full(room.dropLast(1) + room.first()))
        assertFalse(HomeGrid.full(room.dropLast(1) + room.last().copy(row = 3)))
    }

    @Test fun newRoomsKeepTheCentreAndCatTreeClear() {
        for (pet in PetType.entries) {
            val slots = HomeGrid.starters(pet.name.lowercase())
            assertEquals(DecorationCatalog.starters.map { it.id }.toSet(), slots.map { it.decorationId }.toSet())
            assertEquals(slots.size, slots.distinctBy { it.column to it.row }.size)
            assertTrue(slots.all { HomeGrid.isValid(it.column, it.row) })
            assertFalse(slots.any { it.column == 2 && it.row == 2 })
            if (pet == PetType.GINGER) assertTrue(slots.all { it.column >= 2 })
        }
    }
}
