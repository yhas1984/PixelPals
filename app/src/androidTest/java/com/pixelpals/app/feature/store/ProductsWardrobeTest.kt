package com.pixelpals.app.feature.store

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.core.visuals.WardrobeIndex
import com.pixelpals.app.core.visuals.WardrobeStorage
import com.pixelpals.app.data.backup.EquippedLookBackup
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Separate invocations intentionally lose every in-memory selection, including trial previews. */
class ProductsWardrobeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app by lazy { AppServices.repository(context) }
    private val manager by lazy { ProgressBackupManager(context) }
    private val snapshot by lazy { File(context.filesDir, "wardrobe-snapshot.json") }
    private val pet = PetType.CORGI
    private val prefs by lazy { WardrobeStorage.preferences(context) }

    @Before fun isolate() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && context.packageName in setOf("com.pixelpals.app.backupqaproducts",
            "com.pixelpals.app.backupqabombero6") &&
            args.getString("disposablePackage") == context.packageName && args.getString("wardrobe") == "true")
    }

    /** First boot after installing the candidate over the real pre-pilot flags. */
    @Test fun migrate(): Unit = runBlocking {
        check(prefs.getBoolean("corgi_explorer", false))
        check(app.isProductOwned(PetLook.EXPLORER.product))
        check(PetLook.savedFor(pet) == PetLook.EXPLORER)
        val before = app.getCoinBalance(null)
        app.getStoreCatalog(pet)
        check(prefs.getString("product/CORGI", null) == PetLook.EXPLORER.product)
        check(app.getCoinBalance(null) == before)
        check(prefs.edit().commit())
    }

    @Test fun saveAll(): Unit = runBlocking {
        check(!snapshot.exists())
        val outfits = PetLook.entries
        val missing = outfits.filterNot { app.isProductOwned(it.product) }
        val coins = missing.sumOf { it.price }
        app.grantCoins(null, coins + 73 - app.getCoinBalance(null))
        for (look in outfits) {
            val before = app.getCoinBalance(null)
            val quote = CoinQuote(before, look.price)
            val purchased = app.purchaseLook(look.pet, look, quote)
            check(purchased == if (look in missing) CoinSpendResult.Purchased else CoinSpendResult.AlreadyOwned)
            app.equipLook(look.pet, look, true)
            check(app.purchaseLook(look.pet, look, quote) == CoinSpendResult.AlreadyOwned)
            check(PetLook.savedFor(look.pet) == look)
            check(PetGrowthStore(context).debugSetStage(look.pet, PetStage.BABY))
        }
        check(app.getCoinBalance(null) == 73)
        val all = manager.snapshot()
        check(all.equippedLooks?.map { it.productId }?.toSet() == outfits.associateBy { it.pet }.values.map { it.product }.toSet())
        snapshot.writeText(ProgressBackupCodec.encode(all))
        for (look in outfits) {
            app.equipLook(look.pet, look, false)
            check(PetGrowthStore(context).debugSetStage(look.pet, PetStage.ADULT))
        }
        try {
            TrialAppearance.show(PetLook.SAILOR, false, 60_000)
            check(PetLook.SAILOR.equipped() && !PetLook.SAILOR.saved())
            check(manager.snapshot().equippedLooks?.all { it.productId == WardrobeIndex.ORIGINAL } == true)
        } finally {
            TrialAppearance.show(null, false, 0)
        }
    }

    @Test fun restoreAll(): Unit = runBlocking {
        check(PetLook.entries.none { it.saved() })
        val original = manager.snapshot()
        val previous = requireNotNull(ProgressBackupCodec.decode(snapshot.readText()))
        manager.restore(previous)
        check(PetLook.entries.filter { it.saved() }.toSet() == PetLook.entries.associateBy { it.pet }.values.toSet())
        // Old snapshots and unrelated or missing products must preserve the live selection.
        manager.restore(previous.copy(equippedLooks = null))
        for (invalid in listOf("look_unlisted", PetLook.PRINCESS.product)) {
            manager.restore(previous.copy(equippedLooks = listOf(EquippedLookBackup("corgi", invalid))))
            check(PetLook.FIREFIGHTER.saved())
            check(!app.isProductOwned("look_unlisted"))
        }
        manager.restore(original)
        check(PetLook.entries.none { it.saved() })
        manager.restore(previous)
        check(app.getCoinBalance(null) == 73)
    }

    @Test fun coldStart(): Unit = runBlocking {
        check(snapshot.exists() && app.getCoinBalance(null) == 73)
        val expected = requireNotNull(ProgressBackupCodec.decode(snapshot.readText()))
        val actual = manager.snapshot()
        check(actual.equippedLooks == expected.equippedLooks)
        check(actual.equippedCosmetics == expected.equippedCosmetics)
        for (look in PetLook.entries) {
            val selected = look == PetLook.allFor(look.pet).last()
            check(app.isProductOwned(look.product) && look.saved() == selected && look.equipped() == selected) { look.name }
            check(actual.growth?.single { it.petId == look.pet.name.lowercase() }?.stage == PetStage.BABY)
            check(PetGrowthStore(context).debugSetStage(look.pet, PetStage.ADULT))
            check(look.saved() == selected && look.equipped() == selected)
        }
        check(app.getCoinBalance(null) == 73)
    }

    @Test fun unownedSelectionCannotReplaceLocalProgress(): Unit = runBlocking {
        val look = PetLook.COQUETTE
        check(!app.isProductOwned(look.product) && !look.saved())
        val before = app.getCoinBalance(null)
        val forged = manager.snapshot().copy(equippedLooks = listOf(EquippedLookBackup("ginger", look.product)))
        manager.restore(requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(forged))))
        check(!look.saved() && !app.isProductOwned(look.product) && app.getCoinBalance(null) == before)
    }

    /** Synthetic products stay in test code. This verifies storage, not real B artwork or its checkout. */
    @Test fun twoOutfitsInEitherOrder() {
        val file = context.getSharedPreferences("qa_pair", 0)
        val a = PetLook.EXPLORER.product
        val b = "look_corgi_test_b"
        check(file.edit().clear().putBoolean("corgi_explorer", true).commit())
        fun store(items: List<String>) = WardrobeStorage(WardrobeIndex(items, listOf(a), { pet }, { it }))
        val first = store(listOf(b, a))
        first.save(file, b, false)
        check(first.read(file, pet) == a)
        first.migrate(file, emptySet())
        check(!file.contains("product/CORGI"))
        first.migrate(file, setOf(a))
        check(first.read(file, pet) == a)
        first.save(file, b, true)
        check(!file.getBoolean("corgi_explorer", true))
        first.save(file, a, false)
        val second = store(listOf(a, b))
        check(second.read(file, pet) == b)
        second.save(file, a, true)
        check(first.read(file, pet) == a)
        first.save(file, a, false)
        check(second.read(file, pet) == null)
    }
}
