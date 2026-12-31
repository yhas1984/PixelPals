package com.pixelpals.app.feature.store

import android.content.Context
import android.os.Bundle
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.ExtraSales
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.home.CompanionPreferences
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*

/** One persistent test installation. Each step is another APK, never a switch in the running app. */
internal class SaleUpdateProbe(private val context: Context, private val step: String, private val mask: String) {
    private val wallet = AppServices.repository(context)
    private val wishes = ExtraWishes(context)
    private val legacy = "tint_golden"
    private val acquired = listOf("touch_bloom", "trail_honey", "aura_lanterns")
    private val remaining = listOf("touch_ripple", "trail_comet", "aura_prism")
    private val active = remaining.filterIndexed { index, _ -> mask[index] == '1' }
    private val old = step == "legacy"
    val returnTitle = remaining.first().takeIf { it in active }?.let { item(it).displayName }
    val paid = if (old) listOf(legacy) else listOf(legacy) + acquired
    val coins = if (old) 960 else 750
    private val actor = PetType.CORGI
    private val ledger = File(context.getExternalFilesDir(null), "updates.tsv")
    private fun item(id: String) = requireNotNull(CosmeticCatalog.findById(context, id))

    fun prepare() = runBlocking {
        require(mask.matches(Regex("[01]{3}")))
        assertEquals(12, PetType.entries.size)
        assertEquals(active, remaining.filter { ExtraSales.current.offers(item(it)) })
        when (step) {
            "legacy" -> {
                check(!ledger.exists() && mask == "000")
                CompanionPreferences(context).hasSeenIntroduction = true
                SelectedPetStore(context).save(actor)
                wallet.grantCoins(null, 1000 - wallet.getCoinBalance(null))
                buy(legacy, 40)
                ledger.writeText("step\tmask\tcoins\towned\tpets\toffers\tblocked\tgoal\n")
            }
            "purchase" -> {
                check(ledger.exists() && mask == "111")
                assertEquals(960, wallet.getCoinBalance(null))
                acquired.zip(listOf(60, 80, 70)).forEach { (id, price) -> buy(id, price) }
                for (id in remaining) {
                    assertTrue(wishes.toggle(actor, item(id)))
                    wishes.remember(actor, item(id), Bundle().apply {
                        putString("pet", actor.name)
                        putString("id", id)
                        putString("age", PetStage.ADULT.name)
                        putBoolean("desktop", true)
                    })
                }
                wishes.rememberReturn(actor, remaining.first())
            }
            "closed" -> check(mask == "000")
            "resume" -> check(mask == "111")
            else -> check(step == "partial" && mask != "000" && mask != "111")
        }
        // Try stale checkout confirmations with enough credit and the correct, current price.
        for (id in remaining - active.toSet()) {
            val quote = CoinQuote(coins, requireNotNull(item(id).coinPrice))
            assertEquals(CoinSpendResult.Failure("Unavailable cosmetic"),
                wallet.purchaseCosmeticWithCoins("corgi", id, quote))
            assertFalse(wallet.isCosmeticOwned(item(id).productId))
        }
        for (id in paid) {
            val quote = CoinQuote(coins, requireNotNull(item(id).coinPrice))
            assertEquals(CoinSpendResult.AlreadyOwned, wallet.purchaseCosmeticWithCoins("corgi", id, quote))
        }
        assertEquals(coins, wallet.getCoinBalance(null))
        verifySlots()
    }

    private suspend fun buy(id: String, price: Int) {
        assertEquals(CoinSpendResult.Purchased, wallet.purchaseCosmeticWithCoins("corgi", id,
            CoinQuote(wallet.getCoinBalance(null), price)))
        for (pet in PetType.entries) wallet.setEquippedCosmetic(pet.name.lowercase(), id)
    }

    private fun verifySlots() {
        for (pet in PetType.entries) {
            val equipment = wallet.getCosmeticEquipment(pet.name.lowercase())
            for (id in paid) assertTrue("$pet lost $id", id in equipment)
            assertFalse(legacy in equipment.visible(true))
            if (!old) for (id in acquired) assertTrue(id in equipment.visible(true))
        }
    }

    fun record(state: StoreUiState) {
        assertEquals(actor, state.selectedPet)
        assertEquals(paid.map { item(it).productId }.toSet(), state.ownedCosmeticIds)
        assertEquals((paid + active).filter { item(it).pilot }.toSet(),
            state.cosmetics.filter { it.pilot }.map { it.id }.toSet())
        for (stage in PetStage.entries) {
            val mine = ExtraFilters(collection = ExtraCollection.OWNED).rows(state, stage)
                .filterIsInstance<CosmeticCatalogRow.Item>()
            assertEquals(paid.toSet(), mine.map { it.stableId }.toSet())
            assertTrue(mine.all { it.action == CosmeticAction.EQUIPPED })
            val news = ExtraFilters(type = ExtraType.NEW).rows(state, stage)
                .filterIsInstance<CosmeticCatalogRow.Item>()
            assertEquals(active.toSet(), news.map { it.stableId }.toSet())
            assertTrue(news.all { it.action == CosmeticAction.BUY })
        }
        assertEquals(active.reversed(), wishes.list(state))
        val goal = wishes.goal(state)?.id
        assertEquals(remaining.first().takeIf { it in active }, goal)
        if (!old) for (id in remaining) {
            val trial = requireNotNull(wishes.trial(actor, item(id)))
            assertEquals(PetStage.ADULT.name, trial.getString("age"))
            assertTrue(trial.getBoolean("desktop"))
        }
        verifySlots()
        ledger.appendText("$step\t$mask\t$coins\t${paid.size}\t${PetType.entries.size}\t${active.size}\t" +
            "${remaining.size - active.size}\t${goal ?: "-"}\n")
    }
}
