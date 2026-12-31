package com.pixelpals.app.feature.store

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.inspector.WindowInspector
import androidx.test.filters.SdkSuppress
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.core.visuals.PatitoSailor
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.MainActivity
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.data.repository.PixelPalsRepository
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only a fresh, disposable installation may run these ordered process tests. */
class SailorWardrobeTest : WardrobeTest(PetLook.SAILOR)

class BloopWardrobeTest : WardrobeTest(PetLook.ILLUSIONIST)

abstract class WardrobeTest(private val look: PetLook) {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = look.pet
    private val bloop = look == PetLook.ILLUSIONIST
    private val other = if (bloop) PetLook.SAILOR else PetLook.ILLUSIONIST
    private val style = if (bloop) "illusionist" else "sailor"
    private val magic = if (bloop) R.string.illusionist_magic else R.string.sailor_fly
    private val rest = if (bloop) R.string.illusionist_sleep else R.string.sailor_swim

    private suspend fun activeAtHome(): Boolean {
        val motion = HomeLocomotion.load(context, pet)
        return if (bloop) motion.illusionist else motion.sailor
    }
    private val repo by lazy { AppServices.repository(context) }
    private val growth by lazy { PetGrowthStore(context) }
    private val output = File(context.cacheDir, "wardrobe")
    private lateinit var current: MainActivity
    private lateinit var screen: ActivityScenario<MainActivity>

    @Before fun isolate() {
        val disposable = "com.pixelpals.app.backupqailusion6"
        val finalCheck = "com.pixelpals.app.backupqailusion7"
        assumeTrue(context.packageName in setOf(disposable, finalCheck) || (!bloop && context.packageName in
            setOf("com.pixelpals.app.backupqamarino6", "com.pixelpals.app.backupqamarino7")))
        output.mkdirs()
    }

    @Test fun rollbackAndConcurrentAdultPurchase(): Unit = runBlocking {
        val memory = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            check(growth.debugSetStage(pet, PetStage.ADULT))
            val isolated = PixelPalsRepository(context, memory)
            isolated.grantCoins(null, look.price)
            val db = memory.openHelper.writableDatabase
            db.execSQL("CREATE TRIGGER failed_sale BEFORE INSERT ON owned_product " +
                "BEGIN SELECT RAISE(ABORT, 'simulated failed insert'); END")
            check(runCatching { isolated.purchaseLook(pet, look) }.isFailure)
            check(isolated.getCoinBalance(null) == look.price && !isolated.isCosmeticOwned(look.product))
            db.execSQL("DROP TRIGGER failed_sale")
            val results = List(3) { async(Dispatchers.IO) { isolated.purchaseLook(pet, look) } }.awaitAll()
            check(results.count { it == CoinSpendResult.Purchased } == 1)
            check(results.count { it == CoinSpendResult.AlreadyOwned } == 2)
            check(isolated.getCoinBalance(null) == 0)
        } finally { memory.close() }
    }

    @Test fun buyAndGrow(): Unit = runBlocking {
        SelectedPetStore(context).save(pet)
        check(growth.debugSetStage(pet, PetStage.BABY))
        check(repo.purchaseLook(other.pet, look) is CoinSpendResult.Failure)
        check(runCatching { repo.equipLook(pet, look, true) }.isFailure)
        repo.grantCoins(null, look.price - 1 - repo.getCoinBalance(null))
        check(repo.purchaseLook(pet, look) == CoinSpendResult.InsufficientFunds)
        shop {
            open("catalog-baby")
            capture("short")
            if (bloop) {
                press(R.string.growth_stage_adult)
                press(R.string.explorer_plain)
                press(R.string.growth_stage_baby)
                press(look.style)
            }
            press(R.string.growth_stage_adult)
            press(magic)
            capture(if (bloop) "adult-magic" else "adult-fly")
            press(R.string.explorer_plain)
            capture("adult-original")
            if (bloop) {
                press(rest)
                capture("adult-original-sleep")
            }
            press(look.style)
            press(rest)
            capture(if (bloop) "adult-sleep" else "adult-swim")
            press(R.string.growth_stage_baby)
            capture(if (bloop) "baby-sleep" else "baby-swim")
            press(R.string.explorer_plain)
            capture("baby-original")
        }
        check(growth.stageOf(pet) == PetStage.BABY && !look.equipped())
        check(repo.getCoinBalance(null) == look.price - 1)
        repo.grantCoins(null, 38)
        shop {
            open()
            press(if (bloop) R.string.illusionist_heart else R.string.explorer_walk)
            capture(if (bloop) "baby-love" else "baby-walk")
            press(R.string.explorer_buy, look.price)
            capture("confirm")
            press(android.R.string.cancel)
            check(repo.getCoinBalance(null) == look.price + 37 && !repo.isCosmeticOwned(look.product))
            if (bloop) {
                press(R.string.explorer_buy, look.price)
                press(R.string.growth_stage_adult)
                press(R.string.growth_stage_baby)
                check(!repo.isCosmeticOwned(look.product))
            }
            press(R.string.explorer_buy, look.price)
            Thread.sleep(450)
            press(R.string.explorer_yes)
            waitForAction(CosmeticAction.EQUIP)
            capture("owned")
            check(!look.equipped() && repo.getCoinBalance(null) == 37)
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
            capture("equipped-baby")
            check(activeAtHome())
        }
        check(repo.getCoinBalance(null) == 37 && look.equipped())
        check(!other.equipped() && !repo.isCosmeticOwned(other.product))
        // End this process immediately. The next invocation must recover the adult and the outfit.
        check(growth.completeEvolution(pet))
    }

    @Test fun reopenAdultWardrobe(): Unit = runBlocking {
        check(growth.stageOf(pet) == PetStage.ADULT) { "Growth stage missing after restart" }
        check(look.equipped()) { "Outfit missing after restart" }
        check(repo.isCosmeticOwned(look.product) && repo.getCoinBalance(null) == 37)
        check(repo.purchaseLook(pet, look) == CoinSpendResult.AlreadyOwned)
        check(activeAtHome())
        shop {
            open("catalog-adult")
            waitForAction(CosmeticAction.EQUIPPED)
            capture("equipped-adult")
            press(R.string.store_unequip_button)
            waitForAction(CosmeticAction.EQUIP)
            capture("removed")
            check(!activeAtHome())
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
            check(activeAtHome())
            check(repo.getCoinBalance(null) == 37)
        }
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun wardrobeToLauncher(): Unit = runBlocking {
        assumeTrue(context.packageName.endsWith(if (bloop) ".backupqailusion7" else ".backupqamarino7"))
        check(android.provider.Settings.canDrawOverlays(context) && !PetService.isRunning)
        check(look.equipped() && repo.isCosmeticOwned(look.product))
        val before = repo.getCoinBalance(null)
        val stageBefore = growth.stageOf(pet)
        val report = File(output, "handoff.csv")
        report.writeText("stage,action,atlas,coins\n")
        fun overlay(): PetView? = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>().singleOrNull()
        try {
            for (age in PetStage.entries) {
                check(growth.debugSetStage(pet, age))
                for (equip in listOf(false, true)) {
                    lateinit var updated: PetView
                    shop {
                        open()
                        if (!PetService.isRunning) screen.onActivity { PetService.requestPetChange(it, pet) }
                        lateinit var previous: PetView
                        await("hidden overlay") { _, _ ->
                            val currentView = overlay() ?: return@await false
                            previous = currentView
                            !previous.isShown && PetService.isOwnAppForeground
                        }
                        press(if (equip) R.string.store_equip_button else R.string.store_unequip_button)
                        waitForAction(if (equip) CosmeticAction.EQUIPPED else CosmeticAction.EQUIP)
                        await("reloaded overlay") { _, _ ->
                            updated = overlay() ?: return@await false
                            updated !== previous && !updated.isShown && updated.petStage == age
                        }
                        press(R.string.explorer_close)
                    }
                    withContext(Dispatchers.Main) {
                        withTimeout(12000) {
                            while (PetService.isOwnAppForeground || !updated.isShown) delay(50)
                        }
                        val actor = updated.awaitInstinctActor()
                        val spec = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
                        val path = (spec.get(actor) as? PetAtlasSpec)?.atlasPath
                        val dressed = if (bloop) BloopIllusionist.owns(path) else PatitoSailor.owns(path)
                        check(overlay() === updated && updated.petType == pet && dressed == equip)
                        if (bloop) check(if (equip) path?.startsWith(BloopIllusionist.folder(age) + "/") == true else path == null)
                        delay(600)
                        save(updated, "handoff-${age.id}-" + if (equip) style else "original")
                        val coins = repo.getCoinBalance(null)
                        check(coins == before)
                        report.appendText("${age.id},$equip,${path ?: "loose"},$coins\n")
                    }
                }
                withContext(Dispatchers.Main) {
                    PetService.stopPet(context)
                    withTimeout(10000) { while (PetService.isRunning || overlay() != null) delay(50) }
                }
            }
        } finally {
            if (PetService.isRunning) PetService.stopPet(context)
            growth.debugSetStage(pet, stageBefore)
            repo.equipLook(pet, look, true)
        }
    }

    @Test fun fittingMemory(): Unit = runBlocking {
        assumeTrue(bloop || context.packageName.endsWith(".backupqamarino7"))
        check(repo.isCosmeticOwned(look.product) && look.equipped())
        val report = SailorMemoryReport(File(output, "shop.csv"))
        val previous = growth.stageOf(pet)
        val funds = repo.getCoinBalance(null)
        shop {
            val passes = when {
                !bloop -> 3
                context.packageName.endsWith(".backupqailusion7") -> 12
                else -> 6
            }
            for (pass in 1..passes) for (stage in PetStage.entries) {
                val key = "${stage.id},$pass"
                open()
                press(if (stage == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult)
                press(magic)
                lateinit var fitting: LookFittingRoom
                lateinit var popup: Dialog
                await("preview") { _, store ->
                    val tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().single()
                    fitting = tab.javaClass.getDeclaredField("fitting").apply { isAccessible = true }.get(tab) as LookFittingRoom
                    popup = checkNotNull(dialog(store))
                    fitting.ready && fitting.hasWindowFocus()
                }
                val cache = fitting.javaClass.getDeclaredField("comparison").apply { isAccessible = true }
                val bytes = when {
                    bloop -> (if (stage == PetStage.BABY) 176 * 176 else 192 * 192) * 12 * 4
                    else -> if (stage == PetStage.BABY) 768 * 768 * 4 else 896 * 896 * 4
                }
                fun measure(plain: Boolean): Int {
                    val sheets = cache.get(fitting) as Map<*, *>
                    check(fitting.ready && sheets.size == if (plain) 2 else 1)
                    check((sheets[true] as Bitmap).allocationByteCount == bytes)
                    if (plain) check((sheets[false] as Bitmap).allocationByteCount == if (bloop) 192 * 192 * 8 * 4 else 4194304)
                    return sheets.values.sumOf { (it as Bitmap).allocationByteCount }
                }
                report.record(fitting, "$key,$style") { measure(false) }
                press(R.string.explorer_plain)
                await("original") { _, _ -> fitting.ready }
                report.record(fitting, "$key,comparison") { measure(true) }
                press(look.style)
                await("return") { _, _ -> fitting.ready && measure(true) > 0 }
                InstrumentationRegistry.getInstrumentation().runOnMainSync { popup.dismiss() }
                await("released") { _, _ -> !fitting.isAttachedToWindow && (cache.get(fitting) as Map<*, *>).isEmpty() }
                report.record(current.window.decorView, "$key,catalog") {
                    check((cache.get(fitting) as Map<*, *>).isEmpty())
                    0
                }
            }
        }
        check(funds == repo.getCoinBalance(null) && growth.stageOf(pet) == previous && look.equipped())
    }

    private suspend fun shop(actions: suspend () -> Unit) {
        screen = ActivityScenario.launch(MainActivity.createIntent(context, PixelPalsDestination.STORE, StoreSection.COSMETICS))
        try {
            screen.onActivity { current = it }
            actions()
        } finally { screen.close() }
    }

    private fun await(label: String, condition: (MainActivity, StoreFragment) -> Boolean) {
        repeat(150) {
            var ready = false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val activity = current
                val store = activity.supportFragmentManager.findFragmentByTag(PixelPalsDestination.STORE.fragmentTag)
                if (store is StoreFragment && store.isResumed) ready = condition(activity, store)
            }
            if (ready) return
            Thread.sleep(80)
        }
        error("Timeout waiting for $label")
    }

    private fun dialog(store: StoreFragment): Dialog? {
        val tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().firstOrNull() ?: return null
        return tab.javaClass.getDeclaredField("previewDialog").apply { isAccessible = true }.get(tab) as? Dialog
    }

    private fun open(catalog: String? = null) {
        await("$style card") { activity, _ ->
            val button = activity.findViewById<Button>(R.id.openExplorer)
            button != null && button.isShown && button.isEnabled && activity.findViewById<ImageView>(R.id.lookIcon).drawable != null
        }
        Thread.sleep(400)
        screen.onActivity { activity ->
            if (catalog != null) save(activity.window.decorView, catalog)
            check(activity.findViewById<Button>(R.id.openExplorer).performClick())
        }
        await("dialog") { _, store -> dialog(store)?.isShowing == true }
    }

    private fun waitForAction(action: CosmeticAction) {
        await(action.name) { _, store ->
            val state = store.getStoreViewModel().uiState.value
            state.activeOperation == null && !state.isRefreshing && state.lookAction(look) == action
        }
    }

    private fun find(view: View, text: String): Button? {
        if (view is Button && view.isShown && view.isEnabled && view.text.toString() == text) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) find(view.getChildAt(i), text)?.let { return it }
        return null
    }

    private fun press(id: Int, vararg args: Int) {
        await(context.resources.getResourceEntryName(id)) { activity, store ->
            val text = activity.getString(id, *args.toTypedArray())
            val root = dialog(store)?.window?.decorView ?: return@await false
            find(root, text)?.performClick() == true
        }
    }

    private fun capture(name: String) {
        Thread.sleep(600)
        await(name) { _, store ->
            val window = dialog(store)?.window ?: return@await false
            if (window.decorView.width == 0) return@await false
            save(window.decorView, name)
            true
        }
    }

    @Test fun previewBounds(): Unit = runBlocking {
        for (stage in PetStage.entries) for (dressed in listOf(false, true)) {
            val name = stage.id + if (dressed) "-$style" else "-original"
            val art = checkNotNull(loadFittingSheet(context, look, stage, dressed))
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                val model = FittingModel(context, look)
                model.layout(0, 0, 820, 492)
                model.show(art, stage, dressed)
                verifyFrames(name, model)
            }
        }
    }

    @Test fun reducedMotionKeepsChosenPose(): Unit = runBlocking {
        assumeTrue(bloop)
        val prefs = com.pixelpals.app.feature.home.CompanionPreferences(context)
        val previous = prefs.reducedMotion
        try {
            prefs.reducedMotion = true
            for (stage in PetStage.entries) for (dressed in listOf(false, true)) {
                val art = checkNotNull(loadFittingSheet(context, look, stage, dressed))
                withContext(Dispatchers.Main) {
                    val model = FittingModel(context, look)
                    model.layout(0, 0, 560, 352)
                    model.show(art, stage, dressed)
                    val elapsed = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
                    val frames = mutableListOf<Bitmap>()
                    for (pose in 0..3) {
                        model.pose = pose
                        val before = Bitmap.createBitmap(560, 352, Bitmap.Config.ARGB_8888)
                        model.draw(Canvas(before))
                        elapsed.setLong(model, 1460)
                        val after = Bitmap.createBitmap(560, 352, Bitmap.Config.ARGB_8888)
                        model.draw(Canvas(after))
                        check(before.sameAs(after) && frames.none { before.sameAs(it) })
                        frames.add(before)
                        after.recycle()
                    }
                    frames.forEach { it.recycle() }
                }
            }
        } finally { prefs.reducedMotion = previous }
    }

    private fun verifyFrames(name: String, model: FittingModel) {
        val clock = model.javaClass.getDeclaredField("elapsed").apply { isAccessible = true }
        val last = model.javaClass.getDeclaredField("last").apply { isAccessible = true }
        val pose = model.javaClass.getDeclaredField("pose").apply { isAccessible = true }
        val saved = pose.getInt(model)
        val background = model.background
        val bitmap = Bitmap.createBitmap(model.width, model.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pixels = IntArray(model.width * model.height)
        val report = File(output, "$name.csv")
        report.writeText("pose,step,top,bottomMargin\n")
        try {
            model.background = null
            val counts = if (bloop) listOf(4, 5, 7, 6) else listOf(1, 6, 10, 7)
            val intervals = if (bloop) listOf(450L, 325L, 230L, 450L) else listOf(0L, 130L, 155L, 250L)
            for ((mode, count) in counts.withIndex()) {
                pose.setInt(model, mode)
                repeat(count) { step ->
                    clock.setLong(model, step * intervals[mode])
                    last.setLong(model, 0)
                    bitmap.eraseColor(0)
                    model.draw(canvas)
                    bitmap.getPixels(pixels, 0, model.width, 0, 0, model.width, model.height)
                    val top = pixels.indexOfFirst { it ushr 24 >= 32 } / model.width
                    val bottom = model.height - 1 - pixels.indexOfLast { it ushr 24 >= 32 } / model.width
                    report.appendText("$mode,$step,$top,$bottom\n")
                    if (bloop && step == listOf(0, 2, 3, 2)[mode]) {
                        model.background = background
                        save(model, "$name-$mode")
                        model.background = null
                    }
                    check((0 until model.height).none { y ->
                        pixels[y * model.width] ushr 24 >= 32 || pixels[(y + 1) * model.width - 1] ushr 24 >= 32
                    })
                    check(top > 0 && bottom > 0) { "$name $mode $step clipped" }
                }
            }
        } finally {
            bitmap.recycle()
            model.background = background
            pose.setInt(model, saved)
            clock.setLong(model, 0)
            last.setLong(model, 0)
        }
    }

    private fun save(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(output, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
