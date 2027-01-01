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
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.core.visuals.PatitoSheets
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
import com.pixelpals.app.feature.overlay.behavior.PetAlphaHitMask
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
    private val look = InstrumentationRegistry.getArguments().getString("product")?.let { id ->
        requireNotNull(PetLook.byProduct(id)).also { require(it.pet == pet) }
    } ?: requireNotNull(PetLook.forPet(pet))
    private val repo by lazy { AppServices.repository(context) }
    private val growth by lazy { PetGrowthStore(context) }
    private val fireDrill = context.packageName == "com.pixelpals.app.backupqabombero7" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName &&
        com.pixelpals.app.BuildConfig.DEBUG && look == PetLook.FIREFIGHTER
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName &&
        com.pixelpals.app.BuildConfig.DEBUG
    private val wholeSheet get() = pet == PetType.PATITO || pet == PetType.BLOOP || AtlasOutfit.forLook(look) != null
    private fun motionPath(choice: PetLook, stage: PetStage): String = when (pet) {
        PetType.PATITO -> PatitoSheets.forLook(choice).motionPath(stage)
        PetType.BLOOP -> BloopWardrobe.forLook(choice).motionPath(stage)
        else -> requireNotNull(AtlasOutfit.forLook(choice)).folder(stage) + "/motion.webp"
    }
    private val detailed get() = fireDrill || collection
    private val output = File(context.cacheDir, "all-looks/${pet.name}")
    private lateinit var current: MainActivity
    private lateinit var screen: ActivityScenario<MainActivity>
    private lateinit var report: SailorMemoryReport
    private val animating = PetView::class.java.getDeclaredField("isAnimating").apply { isAccessible = true }

    @Test fun compare(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12" || detailed)
        if (detailed) assertLauncher()
        check(Settings.canDrawOverlays(context) && !PetService.isRunning)
        check(PetLook.entries.size == 24 && PetLook.entries.map { it.pet }.toSet().size == 12)
        output.mkdirs()
        if (fireDrill) File(output, "depth.csv").writeText("stage,overlap_pixels,unchanged_dog_pixels\n")
        if (fireDrill) File(output, "care.csv").writeText("stage,action,first_row,max_color_error\n")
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
            open(if (detailed) "catalog" else null)
            for (stage in PetStage.entries) {
                press(ageLabel(stage))
                measureFitting(stage)
                press(R.string.explorer_plain)
                awaitFitting(stage, false)
                press(look.style)
                awaitFitting(stage, true)
                val special = when (look) {
                    PetLook.FIREFIGHTER -> R.string.firefighter_jump
                    PetLook.GARDENER, PetLook.CARTOGRAPHER -> R.string.gardener_pinwheel
                    PetLook.NINJA, PetLook.RANGER -> R.string.ninja_hunt
                    PetLook.ASTRAL, PetLook.DAWN -> R.string.astral_magic
                    PetLook.EXPLORER, PetLook.COQUETTE, PetLook.PAINTER -> R.string.explorer_turn
                    PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> R.string.illusionist_magic
                    PetLook.SAILOR, PetLook.RAINCOAT -> R.string.sailor_fly
                    else -> OutfitFitting.labels(look)[2]
                }
                if (look == PetLook.CONDUCTOR) check(special == R.string.conductor_direct)
                press(special)
                if (detailed) delay(210)
                capture("$stage-special")
                if (collection && AtlasOutfit.forLook(look) != null) {
                    press(OutfitFitting.labels(look)[3])
                    delay(320)
                    capture("$stage-fourth")
                }
                if (collection && pet == PetType.BLOOP) {
                    delay(380)
                    capture("$stage-magic")
                    press(R.string.illusionist_sleep)
                    delay(1080)
                    capture("$stage-sleep")
                }
                if (collection && look == PetLook.RAINCOAT) {
                    press(R.string.sailor_swim)
                    delay(520)
                    capture("$stage-swim")
                }
                if (collection && look == PetLook.CARTOGRAPHER) {
                    press(R.string.gardener_shell)
                    delay(1290)
                    capture("$stage-shell")
                }
                if (collection && look == PetLook.RANGER) {
                    press(R.string.ninja_camouflage)
                    delay(575)
                    capture("$stage-camouflage")
                }
                press(when (look) {
                    PetLook.COQUETTE, PetLook.PAINTER -> R.string.coquette_sit
                    PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> R.string.illusionist_hover
                    else -> if (AtlasOutfit.forLook(look) == null) R.string.explorer_stand else OutfitFitting.labels(look)[0]
                })
            }
            if (!owned) {
                press(R.string.explorer_buy, look.price)
                if (detailed) capture("confirm")
                delay(550)
                press(R.string.explorer_yes)
            }
            waitForAction(CosmeticAction.EQUIP)
            if (detailed) capture("unlocked")
            press(R.string.store_equip_button)
            waitForAction(CosmeticAction.EQUIPPED)
            if (detailed) {
                capture("equipped")
                // Compare both ages in the same open dialog. Drop old comparison cells at every change.
                for (pass in 2..5) for (age in PetStage.entries) {
                    press(ageLabel(age))
                    awaitFitting(age, true)
                    press(R.string.explorer_plain)
                    awaitFitting(age, false)
                    press(look.style)
                    press(when {
                        pet == PetType.BLOOP -> if (pass % 2 == 0) R.string.illusionist_heart else R.string.illusionist_magic
                        AtlasOutfit.forLook(look) != null -> OutfitFitting.labels(look)[1 + pass % 2]
                        pass % 2 == 0 -> R.string.explorer_walk
                        pet == PetType.PATITO -> R.string.sailor_fly
                        else -> R.string.explorer_turn
                    })
                    measureFitting(age, pass)
                }
            }
        }
        check(look.equipped() && repo.getCoinBalance(null) == before - (if (owned) 0 else look.price))
        check(repo.purchaseLook(pet, look) == CoinSpendResult.AlreadyOwned)
        for (stage in PetStage.entries) {
            if (stage == PetStage.ADULT) check(growth.completeEvolution(pet))
            check(growth.stageOf(pet) == stage && look.equipped())
            if (detailed) assertLauncher()
            measureDesktop(stage)
            if (look.selection != null || wholeSheet) verifyScene(stage)
            if (fireDrill) verifyParkedBall(stage)
        }
    }

    private fun ageLabel(stage: PetStage): Int =
        if (stage == PetStage.ADULT && pet == PetType.GINGER) R.string.coquette_adult
        else PetStageVisuals.stageLabel(pet, stage)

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

    private suspend fun measureFitting(stage: PetStage, pass: Int = 1) {
        val fitting = awaitFitting(stage, true)
        report.record(fitting, "$stage,$pass,shop") {
            val textures = if (look.selection != null) {
                val art = (field(fitting, "frames") as Map<*, *>)[true] as HomeSpriteFrames
                (field(art, "frames") as List<*>).map { field(requireNotNull(it), "bitmap") as Bitmap }
            } else listOf((field(fitting, "comparison") as Map<*, *>)[true] as Bitmap)
            check(textures.none { it.isRecycled })
            textures.distinct().sumOf { it.allocationByteCount }
        }
        if (pass == 1) capture("$stage-shop")
        if (pass in 2..3) capture("$stage-pose-$pass")
    }

    private suspend fun verifyScene(stage: PetStage) {
        val home = HomeLocomotion.load(context, pet, stage)
        check(when (look) {
            PetLook.FIREFIGHTER -> home.firefighter != null
            PetLook.EXPLORER -> home.explorer != null
            PetLook.COQUETTE, PetLook.PAINTER -> home.coquette?.look == look
            PetLook.ASTRAL, PetLook.DAWN -> home.astral?.look == look
            PetLook.NINJA, PetLook.RANGER -> home.ninja?.look == look
            PetLook.GARDENER, PetLook.CARTOGRAPHER -> home.gardener?.look == look
            PetLook.SAILOR, PetLook.RAINCOAT -> home.duckOutfit?.look == look
            PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> home.ghostOutfit?.look == look
            else -> home.outfitSheet != null && home.atlasOutfit == AtlasOutfit.forLook(look)
        })
        if (look == PetLook.MOUNTAIN_GUIDE) {
            val heat = checkNotNull(com.pixelpals.app.feature.care.YukiMeltArtLoader.load(context.assets, stage))
            check(heat.bitmap === home.outfitSheet && heat.frames == listOf(14, 13, 12))
            check(heat.frameAt(.01f) == 14 && heat.frameAt(.49f) == 13 && heat.frameAt(.96f) == 12)
        }
        home.releasePrivateRest()
        val tools = if (collection && wholeSheet) checkNotNull(com.pixelpals.app.feature.care.PetCare3dPreview.load(context, pet)) else null
        if (look == PetLook.FIREFIGHTER) verifyFirefighterCare(stage)
        else for (action in CareSceneAction.entries) {
            val pack = CarePoseLoader.load(context.assets, pet, stage, action)
            if (wholeSheet) {
                check(pack.spec.atlas.atlasPath.substringBeforeLast("/") == motionPath(look, stage).substringBeforeLast("/"))
                check(pack.bitmap.height < pack.spec.atlas.frameHeight * pack.spec.atlas.rows)
            } else check(pack.shared || pack.cellSize != null) { "$stage $action missing art" }
            if (look == PetLook.ROCKSTAR && action == CareSceneAction.REST) {
                check(pack.spec.foldedWings && pack.firstRow == 3 && pack.bitmap.height == pack.spec.atlas.frameHeight * 2)
                check(pack.spec.timings.getValue(action).durationMs == 5000L)
                check(pack.spec.getFrame(action, 2500) == 19 && pack.spec.getFrame(action, 5000) == 15)
            }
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
                        if (look == PetLook.ROCKSTAR && action == CareSceneAction.REST && tick in listOf(10, 20)) {
                            val cell = field(renderer, "frame", SpeciesCareRenderer::class.java) as Int
                            check(cell == if (tick == 10) 19 else 15)
                        }
                        if (collection && !reduced && (tick in listOf(4, 10, 16) ||
                                look == PetLook.MOUNTAIN_GUIDE && action == CareSceneAction.PLAY && tick in 11..15)) {
                            saveBitmap(bitmap, "$stage-$action-$tick")
                            if (wholeSheet) {
                                bitmap.eraseColor(0)
                                renderer.draw(canvas, pack, scene, false, false)
                                saveBitmap(bitmap, "$stage-$action-room-$tick")
                                renderer.bloop3d = tools
                                for (desktop in listOf(false, true)) {
                                    bitmap.eraseColor(0)
                                    renderer.draw(canvas, pack, scene, false, false, desktopSize = if (desktop) 240 else null)
                                    val host = if (desktop) "overlay" else "home"
                                    saveBitmap(bitmap, "$stage-$action-$host-$tick")
                                }
                                renderer.bloop3d = null
                            }
                        }
                    }
                }
                bitmap.recycle()
            }
            if (!pack.shared) pack.bitmap.recycle()
        }
        val evolution = EvolutionSpritesLoader.load(context, pet)
        check(evolution.baby.width > 0 && evolution.adult.width > 0)
        if (wholeSheet) {
            for ((age, image) in listOf(PetStage.BABY to evolution.baby, PetStage.ADULT to evolution.adult)) {
                val expected = requireNotNull(look.portrait(context.assets, age))
                check(image.sameAs(expected))
                expected.recycle()
                image.recycle()
            }
        }
    }

    /** The compact outfit loads just the four cells for one care. Verify the actual pixels. */
    private suspend fun verifyFirefighterCare(stage: PetStage) {
        val full = CarePoseLoader.load(context.assets, pet, stage)
        val spec = full.spec.atlas
        check(spec.atlasPath == com.pixelpals.app.core.visuals.BomberoSheets.path(stage, "care_v1"))
        check(full.bitmap.height == spec.frameHeight * spec.rows && spec.rows == 6)
        val tile = Bitmap.createBitmap(440, 380, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(tile)
            val desktop = com.pixelpals.app.feature.care.CorgiDesktopCareRenderer()
            val panel = com.pixelpals.app.feature.care.CareSceneRenderer()
            val tools = requireNotNull(com.pixelpals.app.feature.care.PetCare3dPreview.load(context, pet))
            desktop.preview3d = tools
            panel.bloop3d = tools
            for (action in CareSceneAction.entries) {
                val clip = requireNotNull(spec.clip(action.name.lowercase()))
                val row = CarePoseLoader.load(context.assets, pet, stage, action)
                try {
                    check(row.spec.atlas.atlasPath == spec.atlasPath && !row.shared)
                    check(row.bitmap.width == full.bitmap.width && row.bitmap.height == spec.frameHeight)
                    check(clip.frames.all { it / spec.columns == row.firstRow }) { "$stage $action wrong strip" }
                    val expected = IntArray(row.bitmap.width * row.bitmap.height)
                    val actual = IntArray(expected.size)
                    full.bitmap.getPixels(expected, 0, row.bitmap.width, 0, row.firstRow * spec.frameHeight,
                        row.bitmap.width, row.bitmap.height)
                    row.bitmap.getPixels(actual, 0, row.bitmap.width, 0, 0, row.bitmap.width, row.bitmap.height)
                    // Match the phase 4 WebP region decoder test. Alpha must be identical.
                    var maxColorError = 0
                    for (i in expected.indices) {
                        val a = expected[i]
                        val b = actual[i]
                        if (a == b) continue
                        val alpha = a ushr 24
                        check(alpha == b ushr 24) { "$stage $action different silhouette at pixel $i" }
                        for (shift in 0..16 step 8) {
                            val diff = kotlin.math.abs((a shr shift and 255) - (b shr shift and 255))
                            maxColorError = maxOf(maxColorError, (diff * alpha + 127) / 255)
                        }
                    }
                    File(output, "care.csv").appendText("$stage,$action,${row.firstRow},$maxColorError\n")
                    check(maxColorError <= 2) { "$stage $action visible color difference $maxColorError" }
                    val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, full.spec.timings.getValue(action))
                    for (step in 0..10) {
                        scene.advance(scene.timing.durationMs * step / 10 - scene.elapsedMs)
                        tile.eraseColor(0)
                        panel.draw(canvas, full, scene, false, false)
                        check(hasArt(tile)) { "Empty $stage $action home $step" }
                        if (step == 5) saveBitmap(tile, "$stage-$action-home")
                    }
                } finally {
                    row.bitmap.recycle()
                }
                // During desktop fetch, the rolling ball uses the three bite poses of the feeding row.
                val fetch = action == CareSceneAction.PLAY
                val pack = CarePoseLoader.load(context.assets, pet, stage, if (fetch) CareSceneAction.FEED else action)
                try {
                    for (step in 0..10) {
                        tile.eraseColor(0)
                        desktop.draw(canvas, pack, 280, full.spec.timings.getValue(action).durationMs * step / 10,
                            facingLeft = false, reducedMotion = false, action = action, fetchFrame = minOf(step, 2))
                        check(hasArt(tile)) { "Empty $stage $action desktop $step" }
                        if (step == 5) saveBitmap(tile, "$stage-$action-desktop")
                    }
                } finally {
                    pack.bitmap.recycle()
                }
            }
        } finally {
            full.bitmap.recycle()
            tile.recycle()
        }
    }

    private fun hasArt(image: Bitmap): Boolean {
        var visible = 0
        for (x in 0 until image.width step 5) for (y in 0 until image.height step 5) {
            if (image.getPixel(x, y) ushr 24 > 128) visible++
        }
        return visible > 200
    }

    private fun saveBitmap(image: Bitmap, name: String) {
        File(output, "$name.png").outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private suspend fun verifyParkedBall(stage: PetStage) = withContext(Dispatchers.Main) {
        val isolated = com.pixelpals.app.feature.home.IsolatedHomeContext(context)
        val room = com.pixelpals.app.feature.home.HomeSceneView(isolated).apply {
            layout(0, 0, 1000, 760)
            reviewSeed = 376
            reviewHour = 14
        }
        val tile = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            room.loadPet(pet, stage)
            check(room.wearingFirefighter)
            val motion = field(room, "motion") as com.pixelpals.app.feature.home.CompanionMotion
            val ball = com.pixelpals.app.database.HomeDecorationEntity("corgi", "ball", 1, 2)
            val canvas = Canvas(tile)
            fun sample(dog: Boolean, toy: Boolean): IntArray {
                room.showPet = dog
                room.placements = if (toy) listOf(ball) else emptyList()
                room.draw(canvas)
                return IntArray(100 * 100).also { tile.getPixels(it, 0, 100, 262, 550, 100, 100) }
            }
            motion.finishExcursion(false, 312.5f, 650f)
            val empty = sample(false, false)
            val objectOnly = sample(false, true)
            val dogOnly = sample(true, false)
            val together = sample(true, true)
            saveBitmap(tile, "$stage-crossing")
            // Compare high-contrast overlap only. A light or soft cast shadow changes the floor
            // even where the character has no opaque pixels. Antialiasing can blend both layers.
            fun distance(a: Int, b: Int) = maxOf(
                kotlin.math.abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)),
                kotlin.math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)),
                kotlin.math.abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b)))
            val overlap = empty.indices.filter {
                distance(empty[it], objectOnly[it]) > 60 && distance(empty[it], dogOnly[it]) > 60 &&
                    distance(dogOnly[it], objectOnly[it]) > 60
            }
            val visible = overlap.count { distance(together[it], dogOnly[it]) < distance(together[it], objectOnly[it]) }
            check(overlap.size > 1000 && visible > overlap.size * .90f) {
                "$stage parked ball covered Corgi, visible $visible of ${overlap.size}"
            }
            File(output, "depth.csv").appendText("$stage,${overlap.size},$visible\n")
        } finally {
            room.releasePet()
            tile.recycle()
            isolated.clearPreferences()
        }
    }

    private suspend fun verifyCollectionSwitch(stage: PetStage, initial: PetView) {
        val old = requireNotNull(PetLook.forPet(pet))
        if (!repo.isCosmeticOwned(old.product)) {
            repo.grantCoins(null, old.price)
            check(repo.purchaseLook(pet, old) == CoinSpendResult.Purchased)
        }
        check(look.equipped())
        val coins = repo.getCoinBalance(null)
        val store = RepositoryStoreDataSource(context)
        var previous = initial
        for (next in listOf(old, look)) {
            assertLauncher()
            store.changeLook(next, CosmeticAction.EQUIP)
            await("live change $stage $next") {
                val current = windows().singleOrNull()
                current != null && current !== previous && current.isShown && animating.getBoolean(current)
            }
            previous = windows().single()
            val actor = previous.awaitInstinctActor()
            check(PetLook.savedFor(pet) == next)
            check(PetLook.allFor(pet).single { it.equipped() } == next)
            val alpha = field(actor, "spriteHitMask", BaseBehavior::class.java) as PetAlphaHitMask
            val pixels = IntArray(alpha.frameWidth * alpha.frameHeight)
            fun checkMask(index: Int, image: Bitmap, x: Int = 0, y: Int = 0) {
                val width = if (wholeSheet) alpha.frameWidth else image.width
                val height = if (wholeSheet) alpha.frameHeight else image.height
                image.getPixels(pixels, 0, width, x, y, width, height)
                check(pixels.indices.all { i ->
                    alpha.isOpaque(index, i % width, i / width) == (pixels[i] ushr 24 >= 32)
                }) { "$stage $next used another garment hit mask" }
            }
            val review = com.pixelpals.app.core.review.ReviewPortrait.load(context)
            check(review.dressed && review.stage == stage)
            if (wholeSheet) {
                val spec = field(actor, "spriteSheetSpec", BaseBehavior::class.java) as PetAtlasSpec
                val sheet = field(actor, "spriteSheetBitmap", BaseBehavior::class.java) as Bitmap
                check(spec.atlasPath == motionPath(next, stage))
                repeat(spec.frameCount) { index ->
                    checkMask(index, sheet, index % spec.columns * spec.frameWidth, index / spec.columns * spec.frameHeight)
                }
                val expected = requireNotNull(next.portrait(context.assets, stage))
                check(review.bitmap.sameAs(expected))
                expected.recycle()
            } else {
                val (motion, imagePortrait) = when (pet) {
                    PetType.GINGER -> requireNotNull(actor.coquetteArt).run { check(this.look == next); motion to portrait }
                    PetType.LUMI -> requireNotNull(actor.astralArt).run { check(this.look == next); motion to portrait }
                    PetType.MOKI -> requireNotNull(actor.ninjaArt).run { check(this.look == next); motion to portrait }
                    PetType.TARO -> requireNotNull(actor.gardenerArt).run { check(this.look == next); motion to portrait }
                    else -> error("Missing switch check for $pet")
                }
                motion.forEachIndexed { index, image -> checkMask(index, image) }
                if (next == look) check(review.bitmap.sameAs(imagePortrait))
            }
            save(previous, "$stage-switch-$next")
        }
        check(repo.getCoinBalance(null) == coins)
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
                        PetLook.FIREFIGHTER -> com.pixelpals.app.core.visuals.BomberoSheets.owns(spec.atlasPath)
                        PetLook.EXPLORER -> cells?.size == 23
                        PetLook.COQUETTE, PetLook.PAINTER -> actor.coquetteArt?.look == look
                        PetLook.ASTRAL, PetLook.DAWN -> actor.astralArt?.look == look
                        PetLook.NINJA, PetLook.RANGER -> actor.ninjaArt?.look == look
                        PetLook.GARDENER, PetLook.CARTOGRAPHER -> actor.gardenerArt?.look == look
                        PetLook.ILLUSIONIST, PetLook.ICE_CREAM -> BloopWardrobe.forLook(look).owns(spec.atlasPath)
                        PetLook.SAILOR, PetLook.RAINCOAT -> PatitoSheets.forLook(look).owns(spec.atlasPath)
                        else -> spec.atlasPath == requireNotNull(AtlasOutfit.forLook(look)).folder(stage) + "/motion.webp"
                    }) { "$stage ${spec.atlasPath} ${cells?.size}" }
                    val textures = cells ?: listOfNotNull(sheet, actor.firefighterReverse?.reverse)
                    check(textures.none { it.isRecycled })
                    textures.distinct().sumOf { it.allocationByteCount }
                }
                save(view, "$stage-desktop")
                delay(440)
                save(view, "$stage-next")
                if (collection && look != PetLook.forPet(pet) && look != PetLook.FIREFIGHTER) verifyCollectionSwitch(stage, view)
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
                    RepositoryStoreDataSource(context).changeLook(look, action)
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
            val list = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.storeList) ?: return@await false
            val position = PetLook.allFor(pet).indexOf(look)
            val card = list.findViewHolderForAdapterPosition(position)?.itemView
            if (card == null || card.bottom > list.height + 1 && card.height <= list.height) {
                (list.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)
                    ?.scrollToPositionWithOffset(position, 0) ?: list.scrollToPosition(position)
                return@await false
            }
            val button = card.findViewById<Button>(R.id.openExplorer) ?: return@await false
            button.isShown && button.isEnabled && card.findViewById<ImageView>(R.id.lookIcon).drawable != null
        }
        Thread.sleep(400)
        screen.onActivity { activity ->
            if (catalog != null) save(activity.window.decorView, catalog)
            val list = activity.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.storeList)
            val card = requireNotNull(list.findViewHolderForAdapterPosition(PetLook.allFor(pet).indexOf(look))).itemView
            check(card.findViewById<Button>(R.id.openExplorer).performClick())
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
