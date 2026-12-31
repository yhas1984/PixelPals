package com.pixelpals.app.feature.store

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import kotlinx.coroutines.withContext
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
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
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.feature.care.CarePosePack
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.home.HomeSceneView
import com.pixelpals.app.feature.home.IsolatedHomeContext
import com.pixelpals.app.feature.home.replayDesktop
import com.pixelpals.app.feature.home.releaseReplay
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader

/** Never run a purchase, change progress or write a selection on a player's installation. */
class AtlasOutfitTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.valueOf(InstrumentationRegistry.getArguments().getString("pet") ?: "ANGEL")
    private val look = requireNotNull(PetLook.forPet(pet))
    private val outfit = requireNotNull(AtlasOutfit.forLook(look))
    private val repo by lazy { AppServices.repository(context) }
    private val growth by lazy { PetGrowthStore(context) }
    private val output = File(context.cacheDir, "looks/${pet.name}")
    private lateinit var current: MainActivity
    private lateinit var screen: ActivityScenario<MainActivity>

    private fun drawCare(pack: CarePosePack, action: CareSceneAction) {
        val renderer = SpeciesCareRenderer()
        val frame = renderer.javaClass.getDeclaredField("frame").apply { isAccessible = true }
        val bitmap = Bitmap.createBitmap(480, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val spec = pack.spec.atlas
        val total = pack.bitmap.height / spec.frameHeight * spec.columns
        for (reduced in listOf(false, true)) for (desktop in listOf(false, true)) {
            val controller = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
            for (step in 0..20) {
                controller.advance((controller.timing.durationMs * step / 20) - controller.elapsedMs)
                if (step == 20) controller.advance(1L)
                bitmap.eraseColor(0)
                renderer.draw(canvas, pack, controller, reduced, false, desktopSize = if (desktop) 240 else null)
                val index = frame.getInt(renderer)
                check(index - pack.firstFrame in 0 until total) { "$pet $action index=$index out of range" }
                if (!desktop && !reduced && step == 10) {
                    File(output, "${pack.stage}-$action.png").outputStream().use {
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
            }
        }
        bitmap.recycle()
    }



    @Before fun isolate() {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqalooks8")
        check(look.price == 250)
        check(look.prepare(context.assets)) { "Invalid pack $pet" }
        output.mkdirs()
    }

    @Test fun buyAndGrow(): Unit = runBlocking {
        repo.getCatalog(pet).single { it.petType == pet }.productId?.let { repo.grantOwnedProduct(it, "debug_preview") }
        check(repo.isPetUnlocked(pet))
        SelectedPetStore(context).save(pet)
        check(growth.debugSetStage(pet, PetStage.BABY))
        check(repo.purchaseLook(PetType.CORGI, look) is CoinSpendResult.Failure)
        check(runCatching { repo.equipLook(pet, look, true) }.isFailure)
        repo.grantCoins(null, look.price - 1 - repo.getCoinBalance(null))
        check(repo.purchaseLook(pet, look) == CoinSpendResult.InsufficientFunds)
        repo.grantCoins(null, 38)
        shop {
            open("catalog")
            capture("baby")
            press(R.string.growth_stage_adult)
            press(OutfitFitting.labels(look)[2])
            capture("adult")
            press(R.string.explorer_plain)
            capture("plain")
            press(look.style)
            press(R.string.explorer_buy, look.price)
            press(android.R.string.cancel)
            check(repo.getCoinBalance(null) == 287 && !repo.isCosmeticOwned(look.product))
            press(R.string.explorer_buy, look.price)
            Thread.sleep(750)
            press(R.string.explorer_yes)
            capture("confirmed")
            check(SelectedPetStore(context).load() == pet)
            waitForAction(CosmeticAction.EQUIP)
            check(!look.equipped() && repo.getCoinBalance(null) == 37)
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
        }
        check(growth.stageOf(pet) == PetStage.BABY && look.equipped())
        verify(PetStage.BABY)
        check(growth.completeEvolution(pet))
    }

    @Test fun reopen(): Unit = runBlocking {
        check(growth.stageOf(pet) == PetStage.ADULT && look.equipped())
        check(repo.isCosmeticOwned(look.product) && repo.getCoinBalance(null) == 37)
        check(repo.purchaseLook(pet, look) == CoinSpendResult.AlreadyOwned)
        verify(PetStage.ADULT)
        shop {
            open()
            waitForAction(CosmeticAction.EQUIPPED)
            capture("grown")
            press(R.string.store_unequip_button)
            check(SelectedPetStore(context).load() == pet)
            waitForAction(CosmeticAction.EQUIP)
            check(!look.equipped())
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
        }
        check(repo.getCoinBalance(null) == 37 && look.equipped())
    }

    private suspend fun verify(stage: PetStage) {
        val dir = outfit.folder(stage)
        val atlas = outfit.motion(context.assets, stage)
        check(atlas === loadFittingSheet(context, look, stage, true))
        checkNotNull(loadFittingSheet(context, look, stage, false))
        val sprites = EvolutionSpritesLoader.load(context, pet)
        check((if (stage == PetStage.BABY) sprites.baby else sprites.adult).sameAs(outfit.portrait(context.assets, stage)))
        var peak = 0
        for (action in CareSceneAction.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage, action)
            val spec = pack.spec.atlas
            check(spec.atlasPath == "$dir/care_v1.webp")
            val total = pack.bitmap.height / spec.frameHeight * spec.columns
            check(requireNotNull(spec.clip(action.name.lowercase())).frames.all { it - pack.firstFrame in 0 until total })
            drawCare(pack, action)
            peak = maxOf(peak, pack.bitmap.allocationByteCount)
            pack.bitmap.recycle()
        }
        withContext(Dispatchers.Main) {
            val room = HomeSceneView(context).apply {
                layout(0, 0, 850, 646)
                reviewSeed = 42
                reviewHour = 14
                temperatureReader = { 25f }
            }
            val scope = IsolatedHomeContext(context)
            val desktop = scope.replayDesktop(pet, stage, 240)
            try {
                room.loadPet(pet, stage)
                val scene = room.javaClass.getDeclaredField("locomotion").apply { isAccessible = true }.get(room) as HomeLocomotion
                check(scene.outfitSheet === atlas) { "$pet home" }
                save(room, "$stage-home")
                val side = PetArtworkScale.overlayWindowSize(pet, 240, stage)
                desktop.layout(0, 0, side, side)
                val actor = desktop.awaitInstinctActor()
                val base = BaseBehavior::class.java
                check(base.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }.get(actor) === atlas) { "$pet desktop" }
                val spec = base.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }.get(actor) as PetAtlasSpec
                val buffer = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                for (frame in 0 until spec.frameCount) {
                    desktop.currentFrame = frame
                    buffer.eraseColor(0)
                    actor.onDraw(Canvas(buffer), side / 2f, side / 2f)
                    var opaque = 0
                    var hits = 0
                    for (y in 0 until side step 3) for (x in 0 until side step 3) {
                        if (buffer.getPixel(x, y) ushr 24 < 175) continue
                        opaque++
                        if (actor.hitTest(x + .5f, y + .5f, side, side) == true) hits++
                    }
                    check(opaque > 40 && hits > opaque * .85) { "$pet $stage $frame $hits/$opaque" }
                    if (frame == 0) File(output, "$stage-desktop.png").outputStream().use {
                        check(buffer.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                }
                buffer.recycle()
                File(output, "$stage.csv").writeText("$pet,$stage,${spec.frameCount},${atlas.allocationByteCount},$peak\n")
            } finally {
                room.releasePet()
                desktop.releaseReplay()
                scope.clearPreferences()
            }
        }
        check(!atlas.isRecycled)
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
        await("$pet card") { activity, _ ->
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

    private fun save(view: View, name: String) {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(output, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
