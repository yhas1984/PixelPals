package com.pixelpals.app.data.catalog

import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** The pilot is additive. A translation must never become a different entitlement or quote. */
class PilotCatalogTest {
    private val prices = mapOf(
        40 to "tint_golden tint_rose tint_emerald tint_ghost tint_sunset tint_mystic tint_aqua tint_pearl",
        60 to "aura_stars aura_bubbles aura_hearts aura_leaves float_balloon touch_bloom",
        70 to "aura_lanterns",
        80 to "aura_fire aura_butterflies aura_snow float_umbrella float_bolt float_bow float_bone " +
            "float_fish float_cherry touch_ripple trail_honey",
        100 to "float_crown float_wand float_cloud float_tophat float_moon trail_comet aura_prism",
    ).flatMap { (price, names) -> names.split(' ').map { it to price } }.toMap()

    private fun catalog(suffix: String): List<Cosmetic> {
        val file = File("src/main/assets/cosmetics_catalog$suffix.json")
        val rows = JSONObject(file.readText()).getJSONArray("cosmetics")
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            val id = item.getString("id")
            val effect = item.getJSONObject("effect")
            assertEquals(id, id.substringBefore('_'), effect.getString("type"))
            assertEquals("cos_$id", item.getString("productId"))
            assertTrue(id, item.getString("displayName").isNotBlank() && item.getString("description").isNotBlank())
            Cosmetic(id, item.getString("displayName"), item.getString("description"), item.getString("productId"),
                requireNotNull(CosmeticEffect.fromJson(effect, id)), item.getInt("coinPrice"))
        }
    }

    @Test fun previousPricesAndBothLanguagesStayInSync() {
        val es = catalog("")
        val en = catalog("_en")
        for (items in listOf(es, en)) {
            assertEquals(prices.size, items.size)
            assertEquals(prices, items.associate { it.id to it.coinPrice })
            assertEquals(6, items.count { it.pilot })
            assertEquals(490, items.filter { it.pilot }.sumOf { it.coinPrice!! })
        }
        assertEquals(es.associate { it.id to it.effect }, en.associate { it.id to it.effect })
    }

    @Test fun rejectMismatchedRightsAndUnavailableArtWithoutHidingPurchases() {
        val sale = ExtraSales(ExtraSales.Family.entries.toSet())
        val pilot = catalog("").filter { it.pilot }
        val missing = PilotAura.entries.map { it.id }.toSet()
        for (item in pilot) {
            assertFalse(sale.offers(item.copy(productId = "cos_tint_rose")))
            assertFalse(sale.offers(item.copy(coinPrice = -1)))
            for (other in pilot.filterNot { it == item }) {
                assertFalse(sale.offers(item.copy(effect = other.effect)))
            }
            assertEquals(item.id !in missing, sale.visible(item, emptySet(), missing))
            assertTrue(sale.visible(item, setOf(item.productId), missing))
            val aura = item.effect as? CosmeticEffect.AuraEffect ?: continue
            assertFalse(sale.offers(item.copy(effect = aura.copy(count = 0))))
            assertFalse(sale.offers(item.copy(effect = aura.copy(radiusRatio = Float.NaN))))
            assertFalse(sale.offers(item.copy(effect = aura.copy(speed = 0f))))
        }
    }

    @Test fun allEightFamilySwitchCombinationsRetainTheWardrobe() {
        val catalog = catalog("")
        val owned = catalog.mapTo(mutableSetOf()) { it.productId }
        val families = ExtraSales.Family.entries
        for (mask in 0 until (1 shl families.size)) {
            val sale = ExtraSales(families.filterIndexed { i, _ -> mask and (1 shl i) != 0 }.toSet())
            assertEquals(15 + 2 * Integer.bitCount(mask), catalog.count { sale.offers(it) })
            assertTrue(catalog.all { sale.visible(it, owned) })
            assertFalse(catalog.any { it.retired && sale.offers(it) })
            assertTrue(catalog.filter { it.pilot }.all { sale.visible(it, emptySet()) == sale.offers(it) })
        }
    }
}
