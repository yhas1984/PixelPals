package com.pixelpals.app.feature.store

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.EvolutionResult
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.feature.home.HomeLocomotion
import kotlinx.coroutines.Dispatchers
import androidx.room.Room
import com.pixelpals.app.data.repository.PixelPalsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Two independent instrumentation invocations against a new disposable install. */
class ExplorerWardrobeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.CORGI
    private val repo by lazy { AppServices.repository(context) }
    private val dir = File(context.filesDir, "explorer")

    @Before fun disposableOnly() {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaexplorer6" &&
            context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        dir.mkdirs()
    }

    @Test fun missingAdultStripNeverChargesBabyOrLosesOwnership(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("missingStrip") == "true")
        assertTrue(PetGrowthStore(context).beginBaby(pet))
        assertFalse(context.assets.list("looks/corgi_explorer").orEmpty().contains("adulto-care_v1-0.webp"))
        if (repo.isCosmeticOwned(CorgiExplorer.PRODUCT)) {
            assertEquals(CoinSpendResult.AlreadyOwned, repo.purchaseExplorer(pet))
            assertTrue(runCatching { repo.equipExplorer(pet, true) }.isFailure)
            assertTrue(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
            assertEquals(37, repo.getCoinBalance(null))
        } else {
            repo.grantCoins(null, CorgiExplorer.PRICE)
            assertTrue(repo.purchaseExplorer(pet) is CoinSpendResult.Failure)
            assertEquals(CorgiExplorer.PRICE, repo.getCoinBalance(null))
            assertFalse(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        }
        assertNull(HomeLocomotion.load(context, pet, PetStage.BABY, explorerEnabled = true).explorer)
    }

    @Test fun interruptionBetweenDebitAndEntitlementRollsBack(): Unit = runBlocking {
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val isolated = PixelPalsRepository(context, memory)
            isolated.grantCoins(null, 237)
            memory.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_entitlement BEFORE INSERT ON owned_product " +
                    "BEGIN SELECT RAISE(ABORT, 'simulated failed insert'); END"
            )
            assertTrue(runCatching { isolated.purchaseExplorer(pet) }.isFailure)
            assertEquals(237, isolated.getCoinBalance(null))
            assertFalse(isolated.isCosmeticOwned(CorgiExplorer.PRODUCT))
        } finally {
            memory.close()
        }
    }

    @Test fun purchasesOnceAndGrows(): Unit = runBlocking {
        assertFalse(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        SelectedPetStore(context).save(pet)
        val growth = PetGrowthStore(context)
        assertTrue(growth.beginBaby(pet, System.currentTimeMillis() - 8 * 86400000L))
        assertTrue(repo.purchaseExplorer(PetType.GINGER) is CoinSpendResult.Failure)
        assertTrue(runCatching { repo.equipExplorer(pet, true) }.isFailure)
        val extra = CosmeticCatalog.all(context).first { it.coinPrice != null }
        repo.grantCoins(null, 199 + requireNotNull(extra.coinPrice))
        assertEquals(CoinSpendResult.Purchased, repo.purchaseCosmeticWithCoins("corgi", extra.id))
        repo.setEquippedCosmetic("corgi", extra.id)
        assertEquals(CoinSpendResult.InsufficientFunds, repo.purchaseExplorer(pet))
        assertEquals(199, repo.getCoinBalance(null))
        val before = StoreUiState(balance = 199, isInitialLoading = false)
        fitting(PetStage.BABY, before, "try")
        assertFalse(CorgiExplorer.equipped(pet))
        assertEquals(PetStage.BABY, growth.stageOf(pet))
        assertEquals(199, repo.getCoinBalance(null))
        repo.grantCoins(null, 38)
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val concurrent = PixelPalsRepository(context, memory)
        concurrent.grantCoins(null, 237)
        val results = try {
            List(3) { async(Dispatchers.IO) { concurrent.purchaseExplorer(pet) } }.awaitAll().also {
                assertEquals(37, concurrent.getCoinBalance(null))
            }
        } finally {
            memory.close()
        }
        assertEquals(1, results.count { it == CoinSpendResult.Purchased })
        assertEquals(2, results.count { it == CoinSpendResult.AlreadyOwned })
        fitting(PetStage.BABY, before.copy(balance = 237), "shop")
        assertEquals(37, repo.getCoinBalance(null))
        assertTrue(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        assertFalse(CorgiExplorer.equipped(pet))
        assertTrue(runCatching { repo.equipExplorer(PetType.GINGER, true) }.isFailure)
        repo.equipExplorer(pet, true)
        assertNotNull(HomeLocomotion.load(context, pet, PetStage.BABY).explorer)
        assertEquals(extra.id, repo.getEquippedCosmetic("corgi"))
        val rules = GrowthRules.ruleFor(pet)
        rules.requiredCare.forEach { growth.recordBasicCare(pet, it) }
        AppDatabase.getDatabase(context).petBondDao().upsert(PetBondEntity("corgi", bondPoints = rules.requiredBond))
        assertTrue(repo.getGrowthProgress(pet).canEvolve)
        assertEquals(EvolutionResult.Evolved(pet), repo.evolvePet(pet))
        assertTrue(CorgiExplorer.equipped(pet))
        assertEquals(PetStage.ADULT, growth.stageOf(pet))
        assertNotNull(HomeLocomotion.load(context, pet, PetStage.ADULT).explorer)
        assertEquals(CoinSpendResult.AlreadyOwned, repo.purchaseExplorer(pet))
        assertEquals(37, repo.getCoinBalance(null))
        fitting(PetStage.ADULT, before.copy(balance = 37, explorerOwned = true, explorerEquipped = true), "owned")
    }

    @Test fun restoredAfterProcessDeath(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("cold") == "true")
        assertEquals(PetStage.ADULT, PetGrowthStore(context).stageOf(pet))
        assertTrue(CorgiExplorer.equipped(pet))
        assertTrue(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
        assertNotNull(HomeLocomotion.load(context, pet).explorer)
        repo.equipExplorer(pet, false)
        assertNull(HomeLocomotion.load(context, pet).explorer)
        assertEquals(CosmeticCatalog.all(context).first { it.coinPrice != null }.id, repo.getEquippedCosmetic("corgi"))
        repo.equipExplorer(pet, true)
        assertEquals(37, repo.getCoinBalance(null))
        repo.equipExplorer(pet, false)
    }

    private fun find(view: View, text: String): Button? {
        if (view is Button && view.text.toString() == text) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) find(view.getChildAt(i), text)?.let { return it }
        return null
    }

    private suspend fun fitting(age: PetStage, state: StoreUiState, name: String) = withContext(Dispatchers.Main) {
        val theme = ContextThemeWrapper(context, R.style.Theme_PixelPals)
        val owner = object : androidx.lifecycle.ViewModelStoreOwner {
            override val viewModelStore = androidx.lifecycle.ViewModelStore()
        }
        val store = if (name == "shop") androidx.lifecycle.ViewModelProvider(
            owner, StoreViewModel.Factory(context.applicationContext as Application)
        )[StoreViewModel::class.java] else null
        val room = ExplorerFittingRoom(theme, this, age, { action ->
            if (store == null) fail("Unexpected spend") else store.changeExplorer(action)
        }, { fail("Unexpected packs") })
        fun capture(view: View, id: String) {
            val width = (320 * context.resources.displayMetrics.density).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            view.layout(0, 0, width, view.measuredHeight)
            val bitmap = Bitmap.createBitmap(width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(dir, "$name-$id.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            bitmap.recycle()
        }
        try {
            suspend fun refresh() {
                val model = checkNotNull(store)
                withTimeout(8000) {
                    while (model.uiState.value.let { it.isInitialLoading || it.isRefreshing || it.activeOperation != null }) delay(20)
                }
                room.render(model.uiState.value)
            }
            if (store != null) refresh() else room.render(state)
            room.load()
            withTimeout(8000) { while (!room.ready) delay(20) }
            capture(room, "standing")
            fun press(id: Int) = assertTrue(checkNotNull(find(room, context.getString(id))).performClick())
            if (store != null) {
                val buy = checkNotNull(find(room, context.getString(R.string.explorer_buy, 200)))
                buy.performClick()
                capture(room, "confirm")
                press(android.R.string.cancel)
                assertFalse(repo.isCosmeticOwned(CorgiExplorer.PRODUCT))
                assertEquals(237, repo.getCoinBalance(null))
                buy.performClick()
                press(R.string.explorer_yes)
                assertNull(store.uiState.value.activeOperation)
                delay(android.view.ViewConfiguration.getDoubleTapTimeout().toLong() + 40)
                press(R.string.explorer_yes)
                refresh()
                assertTrue(store.uiState.value.explorerOwned)
                capture(room, "purchased")
                press(R.string.store_equip_button)
                refresh()
                assertTrue(CorgiExplorer.equipped(pet))
                capture(room, "equipped")
                press(R.string.store_unequip_button)
                refresh()
                assertFalse(CorgiExplorer.equipped(pet))
                return@withContext
            }
            press(R.string.explorer_walk)
            capture(room, "walk")
            press(R.string.explorer_plain)
            withTimeout(8000) { while (!room.ready) delay(20) }
            capture(room, "original")
            press(if (age == PetStage.BABY) R.string.growth_stage_adult else R.string.growth_stage_baby)
            press(R.string.explorer_look)
            withTimeout(8000) { while (!room.ready) delay(20) }
            press(R.string.explorer_turn)
            // Sample the central pose, even with no foreground window or animation clock.
            val model = ExplorerFittingRoom::class.java.getDeclaredField("stageView").apply {
                isAccessible = true
            }.get(room)
            model.javaClass.getDeclaredField("elapsed").apply {
                isAccessible = true
                setLong(model, 260)
            }
            capture(room, "switched")
            val adapter = CosmeticCatalogAdapter({}, {})
            val card = adapter.onCreateViewHolder(FrameLayout(theme), 2)
            val row = CosmeticCatalogRow.Explorer(age, state.explorerAction, true,
                withContext(Dispatchers.IO) { CorgiExplorer.portrait(context.assets, age) })
            val done = kotlinx.coroutines.CompletableDeferred<Unit>()
            adapter.submitList(listOf(row)) { done.complete(Unit) }
            done.await()
            adapter.onBindViewHolder(card, 0)
            capture(card.itemView, "card")
        } finally {
            room.release()
            owner.viewModelStore.clear()
        }
    }

}
