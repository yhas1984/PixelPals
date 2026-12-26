package com.pixelpals.app.feature.store

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import android.widget.Button
import android.widget.ImageView
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.MainActivity
import com.pixelpals.app.PetService
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.PatitoSailor
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.repository.CoinSpendResult
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.HomeSpriteFrames
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.StoreSection
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

@SdkSuppress(minSdkVersion = 29)
class AllLooksTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pet = PetType.valueOf(InstrumentationRegistry.getArguments().getString("pet") ?: "CORGI")
    private val look = requireNotNull(PetLook.forPet(pet))
    private val repo by lazy { AppServices.repository(context) }
    private val growth by lazy { PetGrowthStore(context) }
    private val output = File(context.cacheDir, "all-looks/${pet.name}")
    private lateinit var current: MainActivity
    private lateinit var screen: ActivityScenario<MainActivity>
    private lateinit var report: SailorMemoryReport
    private val animating = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }

    @Test fun compare(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12")
        check(Settings.canDrawOverlays(context) && !PetService.isRunning)
        check(PetLook.entries.size == 12 && PetLook.entries.map { it.pet }.toSet().size == 12)
        output.mkdirs()
        report = SailorMemoryReport(File(output, "memory.csv"))
        repo.getCatalog(pet).single { it.petType == pet }.productId?.let { repo.grantOwnedProduct(it, "debug_preview") }
        check(repo.isPetUnlocked(pet))
        SelectedPetStore(context).save(pet)
        CompanionPreferences(context).apply {
            hasSeenIntroduction = true
            reducedMotion = false
            restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
        }
        check(growth.debugSetStage(pet, PetStage.BABY))
        for (stage in PetStage.entries) check(look.prepare(context.assets, stage))
        val owned = repo.isCosmeticOwned(look.product)
        if (!owned) repo.grantCoins(null, look.price + 37 - repo.getCoinBalance(null))
        if (look.equipped()) repo.equipLook(pet, look, false)
        val before = repo.getCoinBalance(null)
        shop {
            open()
            for (stage in PetStage.entries) {
                val label = when {
                    stage == PetStage.BABY -> R.string.growth_stage_baby
                    pet == PetType.GINGER -> R.string.coquette_adult
                    else -> R.string.growth_stage_adult
                }
                press(label)
                measureFitting(stage)
                press(R.string.explorer_plain)
                awaitFitting(stage, false)
                press(look.style)
                awaitFitting(stage, true)
                val special = when (look) {
                    PetLook.GARDENER -> R.string.gardener_pinwheel
                    PetLook.NINJA -> R.string.ninja_hunt
                    PetLook.ASTRAL -> R.string.astral_magic
                    PetLook.EXPLORER, PetLook.COQUETTE -> R.string.explorer_turn
                    PetLook.ILLUSIONIST -> R.string.illusionist_magic
                    PetLook.SAILOR -> R.string.sailor_fly
                    else -> OutfitFitting.labels(look)[2]
                }
                press(special)
                capture("$stage-special")
                press(when (look) {
                    PetLook.COQUETTE -> R.string.coquette_sit
                    PetLook.ILLUSIONIST -> R.string.illusionist_hover
                    else -> if (AtlasOutfit.forPet(pet) == null) R.string.explorer_stand else OutfitFitting.labels(look)[0]
                })
            }
            if (!owned) {
                press(R.string.explorer_buy, look.price)
                delay(550)
                press(R.string.explorer_yes)
            }
            waitForAction(CosmeticAction.EQUIP)
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
        }
        check(look.equipped() && repo.getCoinBalance(null) == before - (if (owned) 0 else look.price))
        check(repo.purchaseLook(pet, look) == CoinSpendResult.AlreadyOwned)
        for (stage in PetStage.entries) {
            if (stage == PetStage.ADULT) check(growth.completeEvolution(pet))
            check(growth.stageOf(pet) == stage && look.equipped())
            measureDesktop(stage)
            if (look.selection != null) verifyScene(stage)
        }
    }

    private fun field(owner: Any, name: String, type: Class<*> = owner.javaClass): Any? =
        type.getDeclaredField(name).apply { isAccessible = true }.get(owner)

    private fun awaitFitting(stage: PetStage, dressed: Boolean): LookFittingRoom {
        lateinit var fitting: LookFittingRoom
        await("fitting $stage $dressed") { _, store ->
            val tab = store.childFragmentManager.fragments.filterIsInstance<CosmeticsTabFragment>().single()
            fitting = field(tab, "fitting") as LookFittingRoom
            fitting.ready && fitting.hasWindowFocus() && field(fitting, "stage") == stage &&
                field(fitting, "dressed") == dressed
        }
        return fitting
    }

    private suspend fun measureFitting(stage: PetStage) {
        val fitting = awaitFitting(stage, true)
        report.record(fitting, "$stage,1,shop") {
            val textures = if (look.selection != null) {
                val art = (field(fitting, "frames") as Map<*, *>)[true] as HomeSpriteFrames
                (field(art, "frames") as List<*>).map { field(requireNotNull(it), "bitmap") as Bitmap }
            } else listOf((field(fitting, "comparison") as Map<*, *>)[true] as Bitmap)
            check(textures.none { it.isRecycled })
            textures.distinct().sumOf { it.allocationByteCount }
        }
        capture("$stage-shop")
    }

    private suspend fun verifyScene(stage: PetStage) {
        val home = HomeLocomotion.load(context, pet, stage)
        check(when (look) {
            PetLook.EXPLORER -> home.explorer != null
            PetLook.COQUETTE -> home.coquette != null
            PetLook.ASTRAL -> home.astral != null
            PetLook.NINJA -> home.ninja != null
            PetLook.GARDENER -> home.gardener != null
            else -> false
        })
        for (action in CareSceneAction.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage, action)
            check(pack.shared || pack.cellSize != null) { "$stage $action missing art" }
            if (pet != PetType.CORGI) {
                val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                val bitmap = Bitmap.createBitmap(440, 380, Bitmap.Config.ARGB_8888)
                val renderer = SpeciesCareRenderer()
                val canvas = Canvas(bitmap)
                for (tick in 0..20) {
                    scene.advance(scene.timing.durationMs * tick / 20 - scene.elapsedMs)
                    for (reduced in listOf(false, true)) {
                        bitmap.eraseColor(0)
                        renderer.draw(canvas, pack, scene, reduced, false, desktopSize = 240)
                    }
                }
                bitmap.recycle()
            }
            if (!pack.shared) pack.bitmap.recycle()
        }
        val evolution = EvolutionSpritesLoader.load(context, pet)
        check(evolution.baby.width > 0 && evolution.adult.width > 0)
    }

    private suspend fun measureDesktop(stage: PetStage) {
        try {
            val view = activate(stage, true, true)
            withContext(Dispatchers.Main) {
                await("visible $stage") { !PetService.isOwnAppForeground && view.isShown && animating.getBoolean(view) }
                check(view.petType == pet && view.petStage == stage)
                check((view.layoutParams as WindowManager.LayoutParams).type == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                val actor = view.awaitInstinctActor()
                assertLauncher()
                report.record(view, "$stage,1,desktop") {
                    check(windows().single() === view && animating.getBoolean(view))
                    val type = BaseBehavior::class.java
                    val sheet = field(actor, "spriteSheetBitmap", type) as Bitmap
                    val spec = field(actor, "spriteSheetSpec", type) as PetAtlasSpec
                    val cells = (field(actor, "lookCells", type) as? List<*>)?.filterIsInstance<Bitmap>()
                    check(when (look) {
                        PetLook.EXPLORER -> cells?.size == 23
                        PetLook.COQUETTE -> actor.coquetteArt != null
                        PetLook.ASTRAL -> actor.astralArt != null
                        PetLook.NINJA -> actor.ninjaArt != null
                        PetLook.GARDENER -> actor.gardenerArt != null
                        PetLook.ILLUSIONIST -> BloopIllusionist.owns(spec.atlasPath)
                        PetLook.SAILOR -> PatitoSailor.owns(spec.atlasPath)
                        else -> spec.atlasPath == requireNotNull(AtlasOutfit.forPet(pet)).folder(stage) + "/motion.webp"
                    }) { "$stage ${spec.atlasPath} ${cells?.size}" }
                    val textures = cells ?: listOf(sheet)
                    check(textures.none { it.isRecycled })
                    textures.distinct().sumOf { it.allocationByteCount }
                }
                save(view, "$stage-desktop")
                delay(440)
                save(view, "$stage-next")
                assertLauncher()
            }
        } finally {
            withContext(Dispatchers.Main) {
                PetService.stopPet(context)
                await("stop $stage") { windows().isEmpty() && !PetService.isRunning }
            }
        }
    }

    private fun windows(): List<PetView> = WindowInspector.getGlobalWindowViews().filterIsInstance<PetView>()

    private suspend fun await(label: String, condition: () -> Boolean) {
        val start = SystemClock.elapsedRealtime()
        while (!condition()) {
            check(SystemClock.elapsedRealtime() - start < 12000) {
                "$label running=${PetService.isRunning} foreground=${PetService.isOwnAppForeground} windows=${windows().size}"
            }
            delay(35)
        }
    }

    private suspend fun assertLauncher() = withContext(Dispatchers.IO) {
        val fd = instrumentation.uiAutomation.executeShellCommand("dumpsys activity activities")
        val launcher = ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().useLines { lines ->
            lines.any { "topResumedActivity=" in it && "com.android.launcher/" in it }
        }
        check(launcher) { "OnePlus launcher is not the foreground activity" }
    }

    private suspend fun activate(stage: PetStage, wearing: Boolean, reload: Boolean): PetView {
        AppServices.repository(context).equipLook(pet, look, wearing xor reload)
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { PetService.requestPetChange(it, pet) }
            return withContext(Dispatchers.Main) {
                suspend fun hidden(previous: PetView?): PetView {
                    await("hidden $stage") {
                        val view = windows().singleOrNull()
                        view != null && view !== previous && !view.isShown && !animating.getBoolean(view) &&
                            view.petStage == stage && PetService.isOwnAppForeground
                    }
                    return windows().single()
                }
                val first = hidden(null)
                if (!reload) first else {
                    val action = if (wearing) CosmeticAction.EQUIP else CosmeticAction.EQUIPPED
                    RepositoryStoreDataSource(context).changeLook(pet, action)
                    hidden(first)
                }
            }
        }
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
            state.activeOperation == null && !state.isRefreshing && state.lookAction == action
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
