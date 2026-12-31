package com.pixelpals.app.core.visuals

import com.pixelpals.app.core.domain.PetType
import org.junit.Assert.*
import org.junit.Test

class WardrobeIndexTest {
    private data class Item(val pet: PetType, val id: String)
    private val a = Item(PetType.CORGI, "look_corgi_explorer")
    private val b = Item(PetType.CORGI, "qa_second")
    private val ginger = Item(PetType.GINGER, "look_ginger_coquette")
    private fun catalog(items: List<Item>) = WardrobeIndex(items, listOf(a, ginger), Item::pet, Item::id)

    @Test fun oldProductsRemainAddressableEvenWhenTheirOrderChanges() {
        for (items in listOf(listOf(a, b, ginger), listOf(ginger, b, a))) {
            val index = catalog(items)
            assertEquals(a, index.legacyFor(a.pet))
            assertEquals(setOf(a, b), index.allFor(a.pet).toSet())
            assertEquals(b, index.resolve(b.pet, b.id))
            assertNull(index.resolve(ginger.pet, b.id))
            assertNull(index.legacyFor(PetType.LUMI))
        }
    }

    @Test fun restoringAnUnknownUnownedOrForeignLookNeverFallsBackToTheFirst() {
        val index = catalog(listOf(a, b, ginger))
        for (id in listOf(null, "unlisted", ginger.id, a.id)) {
            assertEquals(b, index.restore(a.pet, id, b) { it != a })
        }
        assertNull(index.restore(a.pet, b.id, null) { false })
        assertEquals(a, index.restore(a.pet, a.id, b) { true })
        assertNull(index.restore(a.pet, WardrobeIndex.ORIGINAL, b) { true })
    }

    @Test fun duplicateProductsAndReservedIdsAreInvalid() {
        for (item in listOf(a, b.copy(id = ginger.id), b.copy(id = WardrobeIndex.ORIGINAL), b.copy(id = ""))) {
            assertThrows(IllegalArgumentException::class.java) { catalog(listOf(a, ginger, item)) }
        }
        assertThrows(IllegalArgumentException::class.java) { catalog(listOf(b, ginger)) }
    }

    @Test fun productionIdsAndLegacyFlagsReferToExactlyTheOriginalTwelve() {
        val old = listOf("corgi_explorer", "ginger_coquette", "lumi_guardian_astral", "moki_ninja_bambu",
            "taro_jardinero", "patito_marinero", "bloop_ilusionista", "angel_mensajero",
            "diablillo_pirata", "yuki_aviador", "menta_princesa", "tela_costurera")
        assertEquals(old.toSet(), PetType.entries.map { pet ->
            val look = requireNotNull(PetLook.forPet(pet))
            assertSame(look, PetLook.byProduct(look.product))
            assertTrue(look in PetLook.allFor(pet))
            assertEquals(pet, look.pet)
            look.product.removePrefix("look_")
        }.toSet())
    }
}
