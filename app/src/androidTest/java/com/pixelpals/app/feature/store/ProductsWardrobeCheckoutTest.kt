package com.pixelpals.app.feature.store

import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.BuildConfig
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.WardrobeIndex
import com.pixelpals.app.core.visuals.WardrobeStorage
import com.pixelpals.app.data.backup.EquippedLookBackup
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.CoinInventory
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.data.repository.WardrobeCheckout
import com.pixelpals.app.database.AppDatabase
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Two catalogue IDs share the real Room wallet. Only the test APK knows garment B. */
class ProductsWardrobeCheckoutTest {
    private data class Garment(val product: String, val price: Int)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app by lazy { AppServices.repository(context) }
    private val db by lazy { AppDatabase.getDatabase(context) }
    private val wallet by lazy { CoinInventory(db) { checkNotNull(db.petBondDao().getByPetId("wallet")) } }
    private val prefs by lazy { context.getSharedPreferences("qa_checkout_pair", 0) }
    private val file by lazy { File(context.filesDir, "qa-checkout-pair.json") }
    private val pet = PetType.CORGI
    private val a = Garment(PetLook.EXPLORER.product, PetLook.EXPLORER.price)
    private val b = Garment("look_corgi_test_b", 280)
    private val refreshes = AtomicInteger()

    private fun catalogue(reverse: Boolean = false) =
        WardrobeIndex(if (reverse) listOf(b, a) else listOf(a, b), listOf(a), { pet }, Garment::product)

    @Before fun isolate() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(BuildConfig.DEBUG && context.packageName == "com.pixelpals.app.backupqaproducts" &&
            args.getString("disposablePackage") == context.packageName && args.getString("wardrobe") == "true")
    }

    private suspend fun seed() {
        check(!app.isProductOwned(a.product) && !app.isProductOwned(b.product))
        check(PetGrowthStore(context).debugSetStage(pet, PetStage.BABY))
        app.grantCoins(null, 553 - app.getCoinBalance(null))
        check(app.purchaseLook(pet, PetLook.EXPLORER, CoinQuote(553, 200)) == CoinSpendResult.Purchased)
        WardrobeStorage(catalogue()).save(prefs, a, true)
        check(app.getCoinBalance(null) == 353)
    }

    private suspend fun buy(
        species: PetType = pet,
        product: String = b.product,
        quote: CoinQuote = CoinQuote(353, 280),
        art: Boolean = true,
        reverse: Boolean = false,
        save: ((Garment) -> Unit)? = null,
    ) = WardrobeCheckout(catalogue(reverse), Garment::price, wallet).purchase(
        species, product, quote, prepare = { art && it == b }, onPass = { it == b },
        keepAfterPass = save, refreshPass = { refreshes.incrementAndGet() },
    )

    private suspend fun verifyBalance() {
        check(app.getCoinBalance(null) == 73)
        for (item in listOf(a, b)) {
            check(app.isProductOwned(item.product))
            val row = checkNotNull(db.ownedProductDao().getByProductId(item.product))
            check(row.productType == "look" && row.source == "soft_currency")
        }
    }

    @Test fun confirmTwiceAndSelect(): Unit = runBlocking {
        seed()
        val store = WardrobeStorage(catalogue())
        check(buy(species = PetType.GINGER) is CoinSpendResult.Failure)
        check(buy(product = "unknown") is CoinSpendResult.Failure)
        check(buy(art = false) is CoinSpendResult.Failure)
        check(buy(quote = CoinQuote(353, a.price)) == CoinSpendResult.QuoteChanged)
        check(buy(quote = CoinQuote(354, b.price)) == CoinSpendResult.QuoteChanged)
        app.grantCoins(null, -74)
        check(buy(quote = CoinQuote(279, b.price)) == CoinSpendResult.InsufficientFunds)
        check(app.getCoinBalance(null) == 279 && !app.isProductOwned(b.product))
        app.grantCoins(null, 74)
        check(refreshes.get() == 0 && store.read(prefs, pet) == a)

        val results = List(2) { async(Dispatchers.IO) { buy() } }.awaitAll()
        check(results.toSet() == setOf(CoinSpendResult.Purchased, CoinSpendResult.AlreadyOwned))
        check(refreshes.get() == 1 && store.read(prefs, pet) == a)
        verifyBalance()
        store.save(prefs, b, true)
        store.save(prefs, a, false)
        val selected = checkNotNull(store.read(prefs, pet))
        check(selected == b)
        val snapshot = ProgressBackupManager(context).snapshot().copy(
            equippedLooks = listOf(EquippedLookBackup("corgi", selected.product)))
        file.writeText(ProgressBackupCodec.encode(snapshot))
    }

    /** Run after force-stopping the preceding case, without clearing application data. */
    @Test fun restartGrowAndRestore(): Unit = runBlocking {
        val index = catalogue(reverse = true)
        val store = WardrobeStorage(index)
        verifyBalance()
        check(store.read(prefs, pet) == b)
        check(PetGrowthStore(context).debugSetStage(pet, PetStage.ADULT))
        check(store.read(prefs, pet) == b)
        store.save(prefs, a, true)
        val saved = checkNotNull(ProgressBackupCodec.decode(file.readText())).equippedLooks!!.single()
        val owned = app.ownedProductIds()
        val restored = index.restore(pet, saved.productId, store.read(prefs, pet)) { it.product in owned }
        store.save(prefs, checkNotNull(restored), true)
        check(store.read(prefs, pet) == b)
        check(buy(reverse = true) == CoinSpendResult.AlreadyOwned)
        check(refreshes.get() == 0)
        verifyBalance()
    }

    @Test fun failedSelectionCanRetryWithoutPayingAgain(): Unit = runBlocking {
        seed()
        val store = WardrobeStorage(catalogue())
        check(buy(save = { error("controlled storage failure") }) == CoinSpendResult.PurchasedUnequipped)
        verifyBalance()
        check(store.read(prefs, pet) == a && refreshes.get() == 1)
        check(buy() == CoinSpendResult.AlreadyOwned)
        store.save(prefs, b, true)
        check(store.read(prefs, pet) == b && refreshes.get() == 1)
        verifyBalance()
    }

    @Test fun failedGrantRollsBackDebit(): Unit = runBlocking {
        seed()
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TEMP TRIGGER qa_reject BEFORE INSERT ON owned_product " +
            "WHEN NEW.productId = 'look_corgi_test_b' BEGIN SELECT RAISE(ABORT, 'qa_reject'); END")
        try {
            val failure = runCatching { buy() }.exceptionOrNull()
            check(failure is android.database.sqlite.SQLiteConstraintException &&
                failure.message.orEmpty().contains("qa_reject")) { "Unexpected result: $failure" }
        } finally {
            sql.execSQL("DROP TRIGGER qa_reject")
        }
        check(app.getCoinBalance(null) == 353 && !app.isProductOwned(b.product))
        check(refreshes.get() == 0 && WardrobeStorage(catalogue()).read(prefs, pet) == a)
        check(buy() == CoinSpendResult.Purchased)
        verifyBalance()
    }
}
