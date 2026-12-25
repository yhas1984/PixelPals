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
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.ExplorerMemoryProbe
import com.pixelpals.app.core.visuals.LumiAstral
import com.pixelpals.app.core.visuals.MokiNinja
import com.pixelpals.app.core.visuals.TaroGardener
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
class ExplorerWardrobeTest : WardrobeContract(PetLook.EXPLORER, "backupqaexplorer6", "explorer")
class GardenerWardrobeTest : WardrobeContract(PetLook.GARDENER, "backupqagardener6", "wardrobeGardener")
class NinjaWardrobeTest : WardrobeContract(PetLook.NINJA, "backupqaninja6", "wardrobeNinja")
class AstralWardrobeTest : WardrobeContract(PetLook.ASTRAL, "backupqaastral6", "wardrobeAstral")
class CoquetteWardrobeTest : WardrobeContract(PetLook.COQUETTE, "backupqacoquette6", "coquette")

abstract class WardrobeContract(private val look: PetLook, private val suffix: String, directory: String) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = look.pet
    private val petId = pet.name.lowercase()
    private val other = PetLook.entries.first { it.pet != pet }
    private fun HomeLocomotion.outfit() = when (look) {
        PetLook.EXPLORER -> explorer?.portrait
        PetLook.COQUETTE -> coquette?.portrait
        PetLook.ASTRAL -> astral?.portrait
        PetLook.NINJA -> ninja?.portrait
        PetLook.GARDENER -> gardener?.portrait
    }
    private val repo by lazy { AppServices.repository(context) }
    private val dir = File(context.filesDir, directory)

    @Before fun disposableOnly() {
        val phaseSeven = (look == PetLook.GARDENER && context.packageName == "com.pixelpals.app.backupqagardener7") ||
            (look == PetLook.NINJA && context.packageName == "com.pixelpals.app.backupqaninja7") ||
            (look == PetLook.COQUETTE && context.packageName == "com.pixelpals.app.backupqacoquette7") ||
            (look == PetLook.ASTRAL && context.packageName == "com.pixelpals.app.backupqaastral7")
        assumeTrue((phaseSeven || context.packageName == "com.pixelpals.app.$suffix") &&
            context.packageName == InstrumentationRegistry.getArguments().getString("disposablePackage"))
        dir.mkdirs()
    }

    @Test fun missingAdultStripNeverChargesBabyOrLosesOwnership(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("missingStrip") == "true")
        assertTrue(PetGrowthStore(context).beginBaby(pet))
        val missing = when (look) {
            PetLook.EXPLORER -> "corgi_explorer/adulto-care_v1-0.webp"
            PetLook.COQUETTE -> "ginger_coquette/adulta-C0.webp"
            PetLook.ASTRAL -> "lumi_guardian_astral/adulto-C0.webp"
            PetLook.NINJA -> "moki_ninja_bambu/adulto-C0.webp"
            PetLook.GARDENER -> "taro_jardinero/adulto-C0.webp"
        }
        assertTrue(runCatching { context.assets.open("looks/$missing").close() }.isFailure)
        if (repo.isCosmeticOwned(look.product)) {
            assertEquals(CoinSpendResult.AlreadyOwned, repo.purchaseLook(pet, look))
            assertTrue(runCatching { repo.equipLook(pet, look, true) }.isFailure)
            assertTrue(repo.isCosmeticOwned(look.product))
            assertEquals(37, repo.getCoinBalance(null))
        } else {
            repo.grantCoins(null, look.price)
            assertTrue(repo.purchaseLook(pet, look) is CoinSpendResult.Failure)
            assertEquals(look.price, repo.getCoinBalance(null))
            assertFalse(repo.isCosmeticOwned(look.product))
        }
        assertNull(HomeLocomotion.load(context, pet, PetStage.BABY, explorerEnabled = true, coquetteEnabled = true, astralEnabled = true, ninjaEnabled = true, gardenerEnabled = true).outfit())
    }

    @Test fun interruptionBetweenDebitAndEntitlementRollsBack(): Unit = runBlocking {
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val isolated = PixelPalsRepository(context, memory)
            isolated.grantCoins(null, look.price + 37)
            memory.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_entitlement BEFORE INSERT ON owned_product " +
                    "BEGIN SELECT RAISE(ABORT, 'simulated failed insert'); END"
            )
            assertTrue(runCatching { isolated.purchaseLook(pet, look) }.isFailure)
            assertEquals(look.price + 37, isolated.getCoinBalance(null))
            assertFalse(isolated.isCosmeticOwned(look.product))
        } finally {
            memory.close()
        }
    }

    @Test fun adultPurchaseAndIndependentSelections(): Unit = runBlocking {
        val growth = PetGrowthStore(context)
        val oldStage = growth.stageOf(pet)
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val previous = PetLook.entries.associateWith { it.selection.value }
        try {
            check(growth.debugSetStage(pet, PetStage.ADULT))
            val isolated = PixelPalsRepository(context, memory)
            isolated.grantCoins(null, look.price + other.price)
            assertEquals(CoinSpendResult.Purchased, isolated.purchaseLook(pet, look))
            assertEquals(other.price, isolated.getCoinBalance(null))
            assertFalse(isolated.isCosmeticOwned(other.product))
            isolated.equipLook(pet, look, true)
            assertNotNull(HomeLocomotion.load(context, pet, PetStage.ADULT).outfit())
            assertEquals(CoinSpendResult.Purchased, isolated.purchaseLook(other.pet, other))
            isolated.equipLook(other.pet, other, true)
            assertTrue(look.equipped() && other.equipped())
            isolated.equipLook(pet, look, false)
            assertFalse(look.equipped())
            assertTrue(other.equipped())
            check(growth.debugSetStage(pet, PetStage.BABY))
            assertEquals(CoinSpendResult.AlreadyOwned, isolated.purchaseLook(pet, look))
            assertEquals(0, isolated.getCoinBalance(null))
        } finally {
            previous.forEach { (item, enabled) -> item.saveSelection(context, enabled) }
            growth.debugSetStage(pet, oldStage)
            memory.close()
        }
    }

    @Test fun reducedMotionDoesNotChangeTheActiveAgeOrSelection(): Unit = runBlocking {
        assumeTrue(look == PetLook.ASTRAL || look == PetLook.NINJA || look == PetLook.GARDENER)
        val settings = CompanionPreferences(context)
        val previous = settings.reducedMotion
        val active = look.equipped()
        val balance = repo.getCoinBalance(null)
        val growth = PetGrowthStore(context)
        val stage = growth.stageOf(pet)
        val state = StoreUiState(selectedPet = pet, balance = balance, isInitialLoading = false,
            lookOwned = repo.isCosmeticOwned(look.product), lookEquipped = active)
        try {
            settings.reducedMotion = true
            for (age in PetStage.entries) fitting(age, state, "still-$age")
            assertEquals(stage, growth.stageOf(pet))
            assertEquals(active, look.equipped())
            assertEquals(balance, repo.getCoinBalance(null))
        } finally {
            settings.reducedMotion = previous
        }
    }

    @Test fun fittingAnimationAndTextureBudget(): Unit = runBlocking {
        assumeTrue(look == PetLook.ASTRAL || look == PetLook.NINJA || look == PetLook.GARDENER)
        val active = look.equipped()
        val balance = repo.getCoinBalance(null)
        val stage = PetGrowthStore(context).stageOf(pet)
        val state = StoreUiState(selectedPet = pet, balance = balance, isInitialLoading = false,
            lookOwned = repo.isCosmeticOwned(look.product), lookEquipped = active)
        val settings = CompanionPreferences(context)
        val previous = settings.reducedMotion
        try {
            settings.reducedMotion = false
            for (age in PetStage.entries) fitting(age, state, "poses-$age")
        } finally {
            settings.reducedMotion = previous
        }
        assertEquals(stage, PetGrowthStore(context).stageOf(pet))
        assertEquals(active, look.equipped())
        assertEquals(balance, repo.getCoinBalance(null))
    }

    @Test fun purchasesOnceAndGrows(): Unit = runBlocking {
        assertFalse(repo.isCosmeticOwned(look.product))
        SelectedPetStore(context).save(pet)
        val growth = PetGrowthStore(context)
        assertTrue(growth.beginBaby(pet, System.currentTimeMillis() - 8 * 86400000L))
        assertTrue(repo.purchaseLook(other.pet, look) is CoinSpendResult.Failure)
        assertTrue(runCatching { repo.equipLook(pet, look, true) }.isFailure)
        val extra = CosmeticCatalog.all(context).first { it.coinPrice != null }
        repo.grantCoins(null, look.price - 1 + requireNotNull(extra.coinPrice))
        assertEquals(CoinSpendResult.Purchased, repo.purchaseCosmeticWithCoins(petId, extra.id))
        repo.setEquippedCosmetic(petId, extra.id)
        assertEquals(CoinSpendResult.InsufficientFunds, repo.purchaseLook(pet, look))
        assertEquals(look.price - 1, repo.getCoinBalance(null))
        val before = StoreUiState(selectedPet = pet, balance = look.price - 1, isInitialLoading = false)
        fitting(PetStage.BABY, before, "try")
        assertFalse(look.equipped())
        assertEquals(PetStage.BABY, growth.stageOf(pet))
        assertEquals(look.price - 1, repo.getCoinBalance(null))
        repo.grantCoins(null, 38)
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val concurrent = PixelPalsRepository(context, memory)
        concurrent.grantCoins(null, look.price + 37)
        val results = try {
            List(3) { async(Dispatchers.IO) { concurrent.purchaseLook(pet, look) } }.awaitAll().also {
                assertEquals(37, concurrent.getCoinBalance(null))
            }
        } finally {
            memory.close()
        }
        assertEquals(1, results.count { it == CoinSpendResult.Purchased })
        assertEquals(2, results.count { it == CoinSpendResult.AlreadyOwned })
        fitting(PetStage.BABY, before.copy(balance = look.price + 37), "shop")
        assertEquals(37, repo.getCoinBalance(null))
        assertTrue(repo.isCosmeticOwned(look.product))
        assertFalse(repo.isCosmeticOwned(other.product))
        assertFalse(other.equipped())
        assertFalse(look.equipped())
        assertTrue(runCatching { repo.equipLook(other.pet, look, true) }.isFailure)
        repo.equipLook(pet, look, true)
        assertNotNull(HomeLocomotion.load(context, pet, PetStage.BABY).outfit())
        assertEquals(extra.id, repo.getEquippedCosmetic(petId))
        val rules = GrowthRules.ruleFor(pet)
        rules.requiredCare.forEach { growth.recordBasicCare(pet, it) }
        AppDatabase.getDatabase(context).petBondDao().upsert(PetBondEntity(petId, bondPoints = rules.requiredBond))
        assertTrue(repo.getGrowthProgress(pet).canEvolve)
        assertEquals(EvolutionResult.Evolved(pet), repo.evolvePet(pet))
        assertTrue(look.equipped())
        assertEquals(PetStage.ADULT, growth.stageOf(pet))
        assertNotNull(HomeLocomotion.load(context, pet, PetStage.ADULT).outfit())
        assertEquals(CoinSpendResult.AlreadyOwned, repo.purchaseLook(pet, look))
        assertEquals(37, repo.getCoinBalance(null))
        fitting(PetStage.ADULT, before.copy(balance = 37, lookOwned = true, lookEquipped = true), "owned")
    }

    @Test fun restoredAfterProcessDeath(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("cold") == "true")
        assertEquals(PetStage.ADULT, PetGrowthStore(context).stageOf(pet))
        assertTrue(look.equipped())
        assertTrue(repo.isCosmeticOwned(look.product))
        assertNotNull(HomeLocomotion.load(context, pet).outfit())
        repo.equipLook(pet, look, false)
        assertNull(HomeLocomotion.load(context, pet).outfit())
        assertEquals(CosmeticCatalog.all(context).first { it.coinPrice != null }.id, repo.getEquippedCosmetic(petId))
        repo.equipLook(pet, look, true)
        assertEquals(37, repo.getCoinBalance(null))
        repo.equipLook(pet, look, false)
    }

    private suspend fun reviewFitting(room: LookFittingRoom, stage: PetStage) {
        val model = LookFittingRoom::class.java.getDeclaredField("stageView")
            .apply { isAccessible = true }.get(room) as View
        val time = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
        val ninja = look == PetLook.NINJA
        val gardener = look == PetLook.GARDENER
        val rows = if (ninja || gardener) 4 else 3
        val sheet = Bitmap.createBitmap(5 * 300, rows * 2 * 184, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff26263a.toInt())
        fun press(id: Int) = assertTrue(checkNotNull(find(room, context.getString(id))).performClick())
        fun row(y: Int, id: Int, times: List<Long>) {
            press(id)
            times.forEachIndexed { x, ms ->
                time.setLong(model, ms)
                canvas.save()
                canvas.translate(x * 300f + 2f, y * 184f + 2f)
                canvas.scale(296f / model.width, 180f / model.height)
                canvas.clipRect(0, 0, model.width, model.height)
                model.draw(canvas)
                canvas.restore()
            }
            if (ninja || gardener) {
                val first = Bitmap.createBitmap(sheet, 2, y * 184 + 2, 296, 180)
                val middle = Bitmap.createBitmap(sheet, 602, y * 184 + 2, 296, 180)
                assertFalse("Frozen $stage row $y, Android animations enabled = " +
                    android.animation.ValueAnimator.areAnimatorsEnabled(), first.sameAs(middle))
                first.recycle()
                middle.recycle()
            }
        }
        for (bank in 0..1) {
            if (bank == 1) {
                press(R.string.explorer_plain)
                withTimeout(8000) { while (!room.ready) delay(20) }
            }
            if (gardener) {
                row(bank * rows, R.string.explorer_walk, listOf(0L, 360L, 720L, 1080L, 1260L))
                val turns = if (bank == 0) listOf(0L, 240L, 360L, 480L, 720L)
                    else listOf(0L, 300L, 600L, 900L, 1200L)
                row(bank * rows + 1, R.string.explorer_turn, turns)
                row(bank * rows + 2, R.string.gardener_shell, listOf(0L, 780L, 1300L, 1820L, 2600L))
                row(bank * rows + 3, R.string.gardener_pinwheel, listOf(0L, 360L, 720L, 1080L, 1440L))
            } else if (ninja) {
                val strike = if (stage == PetStage.BABY) 1150L else 780L
                row(bank * rows, R.string.explorer_walk, listOf(0L, 150L, 300L, 450L, 600L))
                row(bank * rows + 1, R.string.explorer_turn, listOf(0L, 110L, 220L, 330L, 440L))
                row(bank * rows + 2, R.string.ninja_hunt, listOf(0L, strike, strike + 220, strike + 370, strike + 540))
                row(bank * rows + 3, R.string.ninja_camouflage, listOf(0L, 440L, 800L, 860L, 1200L))
            } else {
                row(bank * rows, R.string.explorer_walk, listOf(0L, 115L, 230L, 460L, 805L))
                row(bank * rows + 1, R.string.explorer_turn, listOf(0L, 110L, 220L, 330L, 440L))
                row(bank * rows + 2, R.string.astral_magic, listOf(0L, 690L, 1450L, 2020L, 2420L))
            }
        }
        val preview = ExplorerMemoryProbe.fittingTextures(room, true)
        val original = ExplorerMemoryProbe.fittingTextures(room, false)
        val worn = preview.sumOf { it.allocationByteCount }
        val base = original.sumOf { it.allocationByteCount }
        assertEquals(if (gardener) 26 * 192 * 192 * 4 else if (ninja) 14 * 192 * 192 * 4 else 16 * 216 * 216 * 4, worn)
        assertEquals((if (gardener) 26 else if (ninja) 11 else 17) * 192 * 192 * 4, base)
        withContext(Dispatchers.IO) {
            if (gardener) {
                val art = checkNotNull(TaroGardener.load(context.assets, stage))
                val turns = checkNotNull(TaroGardener.home(context.assets, stage))
                assertEquals(24, preview.count { it in art.motion })
                assertTrue(preview.containsAll(turns))
                assertFalse(original.any { it in preview })
                val plain = checkNotNull(HomeLocomotion.fittingFrames(context, pet, stage, false))
                val target = android.graphics.RectF(0f, 0f, 200f, 200f)
                val feet = android.graphics.RectF()
                for (i in original.indices) {
                    plain.bounds(target, i, feet)
                    assertEquals("Taro original $stage slot $i", 192f, feet.bottom, .01f)
                }
            } else if (ninja) {
                val art = checkNotNull(MokiNinja.load(context.assets, stage))
                val home = checkNotNull(MokiNinja.home(context.assets, stage))
                assertTrue((art.motion + home).containsAll(preview))
                val plain = checkNotNull(HomeLocomotion.fittingFrames(context, pet, stage, false))
                val target = android.graphics.RectF(0f, 0f, 200f, 200f)
                val feet = android.graphics.RectF()
                for (i in MokiNinja.previewFrames.indices) {
                    plain.bounds(target, i, feet)
                    assertEquals("Original $stage frame ${MokiNinja.previewFrames[i]}", 192f, feet.bottom, .01f)
                }
            } else {
                val art = checkNotNull(LumiAstral.load(context.assets, stage))
                assertTrue(art.motion.containsAll(preview))
            }
            File(dir, "bytes-$stage.txt").writeText("${look.name.lowercase()}=$worn\noriginal=$base\n")
            File(dir, "poses-$stage.png").outputStream().use { assertTrue(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
        sheet.recycle()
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
        val room = LookFittingRoom(theme, this, age, look, { action ->
            if (store == null) fail("Unexpected spend") else store.changeLook(look, action)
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
            if (name.startsWith("poses-")) {
                reviewFitting(room, age)
                return@withContext
            }
            fun press(id: Int) = assertTrue(checkNotNull(find(room, context.getString(id))).performClick())
            if (store != null) {
                val buy = checkNotNull(find(room, context.getString(R.string.explorer_buy, look.price)))
                buy.performClick()
                capture(room, "confirm")
                press(android.R.string.cancel)
                assertFalse(repo.isCosmeticOwned(look.product))
                assertEquals(look.price + 37, repo.getCoinBalance(null))
                buy.performClick()
                press(R.string.explorer_yes)
                assertNull(store.uiState.value.activeOperation)
                delay(android.view.ViewConfiguration.getDoubleTapTimeout().toLong() + 40)
                press(R.string.explorer_yes)
                refresh()
                assertTrue(store.uiState.value.lookOwned)
                capture(room, "purchased")
                press(R.string.store_equip_button)
                refresh()
                assertTrue(look.equipped())
                capture(room, "equipped")
                assertFalse(other.equipped())
                press(R.string.store_unequip_button)
                refresh()
                assertFalse(look.equipped())
                return@withContext
            }
            press(R.string.explorer_walk)
            capture(room, "walk")
            if (look == PetLook.ASTRAL || look == PetLook.NINJA || look == PetLook.GARDENER) {
                val (id, label) = when (look) {
                    PetLook.GARDENER -> R.string.gardener_pinwheel to "pinwheel"
                    PetLook.NINJA -> R.string.ninja_hunt to "hunt"
                    else -> R.string.astral_magic to "magic"
                }
                press(id)
                capture(room, label)
                if (name.startsWith("still-")) {
                    val model = LookFittingRoom::class.java.getDeclaredField("stageView")
                        .apply { isAccessible = true }.get(room) as View
                    assertFalse(model.javaClass.getDeclaredField("animated").apply { isAccessible = true }.getBoolean(model))
                    fun image(): Bitmap = Bitmap.createBitmap(model.width, model.height, Bitmap.Config.ARGB_8888)
                        .also { model.draw(Canvas(it)) }
                    val fixed = image()
                    model.javaClass.getDeclaredField("elapsed").apply {
                        isAccessible = true
                        setLong(model, 2000)
                    }
                    assertTrue(fixed.sameAs(image()))
                    repeat(4) {
                        press(R.string.growth_stage_baby)
                        press(R.string.growth_stage_adult)
                    }
                    press(if (age == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult)
                    withTimeout(8000) { while (!room.ready) delay(20) }
                    assertTrue(fixed.sameAs(image()))
                }
            }
            press(R.string.explorer_plain)
            withTimeout(8000) { while (!room.ready) delay(20) }
            capture(room, "original")
            val back = context.getString(R.string.look_return, context.getString(look.style))
            assertTrue(checkNotNull(find(room, back)).performClick())
            withTimeout(8000) { while (!room.ready) delay(20) }
            assertEquals(state.lookEquipped, look.equipped())
            val adult = if (look == PetLook.COQUETTE) R.string.coquette_adult else R.string.growth_stage_adult
            press(if (age == PetStage.BABY) adult else R.string.growth_stage_baby)
            press(look.style)
            withTimeout(8000) { while (!room.ready) delay(20) }
            press(R.string.explorer_turn)
            // Sample the central pose, even with no foreground window or animation clock.
            val model = LookFittingRoom::class.java.getDeclaredField("stageView").apply {
                isAccessible = true
            }.get(room)
            model.javaClass.getDeclaredField("elapsed").apply {
                isAccessible = true
                setLong(model, 260)
            }
            capture(room, "switched")
            val adapter = CosmeticCatalogAdapter({}, {})
            val card = adapter.onCreateViewHolder(FrameLayout(theme), 2)
            val row = CosmeticCatalogRow.Look(look, age, state.lookAction, true,
                withContext(Dispatchers.IO) { look.portrait(context.assets, age) })
            val done = kotlinx.coroutines.CompletableDeferred<Unit>()
            adapter.submitList(listOf(row)) { done.complete(Unit) }
            done.await()
            adapter.onBindViewHolder(card, 0)
            assertEquals(context.getString(look.title), card.itemView.findViewById<android.widget.TextView>(R.id.lookTitle).text.toString())
            capture(card.itemView, "card")
        } finally {
            room.release()
            owner.viewModelStore.clear()
        }
    }

}
