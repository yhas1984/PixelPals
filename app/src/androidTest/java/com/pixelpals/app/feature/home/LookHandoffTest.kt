package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.PatitoRain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.Button
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.visuals.CorgiExplorer
import com.pixelpals.app.core.visuals.GingerSheets
import com.pixelpals.app.core.visuals.TrialAppearance
import com.pixelpals.app.core.visuals.LumiSheets
import com.pixelpals.app.core.visuals.MokiSheets
import com.pixelpals.app.core.visuals.PetLook
import com.pixelpals.app.core.visuals.TaroSheets
import com.pixelpals.app.core.visuals.BloopIceCream
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.BloopSheet
import com.pixelpals.app.core.visuals.MotionSheetCache
import com.pixelpals.app.core.visuals.PatitoSailor
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.feature.care.CareSceneViewModel
import com.pixelpals.app.feature.care.CareStageView
import com.pixelpals.app.feature.care.PetCare3dPreview
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Test

class LookHandoffTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun signalsMatchTheOriginalCropAndSharePixels(): Unit = runBlocking {
        for (pet in PetType.entries) {
            for (action in CareSceneAction.entries.filterNot { it == CareSceneAction.MEDICINE }) {
                val signal = requireNotNull(SignalIcons.load(context, pet, action))
                check(signal === SignalIcons.load(context, pet, action))
                val original = requireNotNull(PetCare3dPreview.loadIcon(context, pet, action))
                val crop = action == CareSceneAction.PET || action == CareSceneAction.CLEAN
                val dx = if (crop) original.width / 3 else 0
                val dy = if (crop) original.height / 3 else 0
                val expected = Bitmap.createBitmap(original, dx, dy, original.width - 2 * dx, original.height - 2 * dy)
                try {
                    check(signal.sameAs(expected)) { "$pet $action" }
                    check(signal !== expected && signal !== original)
                } finally {
                    if (expected !== original) expected.recycle()
                    original.recycle()
                }
            }
        }
    }

    private fun field(holder: Any, name: String): Any? =
        holder.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(holder)

    @Test fun sharedBanksSurviveBothReleaseOrdersAndReload(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12")
        val assets = context.assets
        for (stage in PetStage.entries) for (look in PetLook.entries) {
            // The two resolution variants and preview overrides have separate coverage below.
            if (look == PetLook.ILLUSIONIST || look == PetLook.SAILOR) continue
            fun load(use: MotionSheetCache.Use): List<Bitmap> = when (look) {
                PetLook.FIREFIGHTER -> listOf(com.pixelpals.app.core.visuals.BomberoSheets.obtain(assets, stage, use))
                PetLook.EXPLORER -> requireNotNull(CorgiExplorer.motion(assets, stage, use))
                PetLook.COQUETTE, PetLook.PAINTER -> requireNotNull(GingerSheets.forLook(look).load(assets, stage, use)).motion
                PetLook.ASTRAL, PetLook.DAWN -> requireNotNull(LumiSheets.forLook(look).load(assets, stage, use)).motion
                PetLook.NINJA, PetLook.RANGER -> requireNotNull(MokiSheets.forLook(look).load(assets, stage, use)).motion
                PetLook.GARDENER, PetLook.CARTOGRAPHER -> requireNotNull(TaroSheets.forLook(look).load(assets, stage, use)).motion
                PetLook.ICE_CREAM -> listOf(BloopSheet.motion(assets, BloopIceCream.motionPath(stage), use))
                PetLook.RAINCOAT -> listOf(PatitoRain.motion(assets, PatitoRain.motionPath(stage), use))
                else -> listOf(requireNotNull(AtlasOutfit.forLook(look)).motion(assets, stage, use))
            }
            for (homeFirst in listOf(false, true)) {
                val home = MotionSheetCache.Use()
                val desktop = MotionSheetCache.Use()
                try {
                    val motion = load(home)
                    val extra = when (look) {
                        PetLook.NINJA, PetLook.RANGER -> requireNotNull(MokiSheets.forLook(look).home(assets, stage, home))
                        PetLook.GARDENER, PetLook.CARTOGRAPHER -> requireNotNull(TaroSheets.forLook(look).home(assets, stage, home))
                        else -> emptyList()
                    }
                    val overlay = load(desktop)
                    check(motion == overlay && motion.none { it.isRecycled }) { "$look $stage duplicated" }
                    val first = if (homeFirst) home else desktop
                    first.close()
                    first.close()
                    check(overlay.none { it.isRecycled })
                    (if (homeFirst) desktop else home).close()
                    check((motion + extra).all { it.isRecycled }) { "$look $stage retained" }
                } finally {
                    desktop.close()
                    home.close()
                }
            }
            if (look.selection != null && look != PetLook.FIREFIGHTER) verifyLiveSwitch(look, stage)
        }
    }

    private suspend fun verifyLiveSwitch(look: PetLook, stage: PetStage) = withContext(Dispatchers.Main) {
        val pet = look.pet
        val isolated = IsolatedHomeContext(context)
        val room = HomeSceneView(isolated).apply {
            layout(0, 0, 850, 646)
            reviewSeed = 42
            reviewHour = 14
        }
        val image = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        suspend fun change(enabled: Boolean, apply: Boolean) = when (pet) {
            PetType.CORGI -> room.switchExplorer(enabled) { apply }
            PetType.GINGER -> room.switchCoquette(enabled) { apply }
            PetType.LUMI -> room.switchAstral(enabled) { apply }
            PetType.MOKI -> room.switchNinja(enabled) { apply }
            PetType.TARO -> room.switchGardener(enabled) { apply }
            else -> error("Unexpected live switch $pet")
        }
        fun pixels(sprites: Any): Set<Bitmap> = (field(sprites, "frames") as List<*>)
            .map { field(requireNotNull(it), "bitmap") as Bitmap }.toSet()
        fun current() = pixels(requireNotNull(field(requireNotNull(field(room, "locomotion")), "sprites")))
        try {
            room.loadPet(pet, stage)
            TrialAppearance.show(look, false, 60_000L)
            check(change(true, true))
            val first = current()
            check(!change(true, false) && current() == first)
            room.draw(canvas)
            check(change(false, true))
            check(first.all { it.isRecycled }) { "$pet $stage no longer equipped" }
            room.draw(canvas)
            check(change(true, true))
            val active = current()
            val fitting = requireNotNull(HomeLocomotion.fittingFrames(isolated, look, stage, true))
            val borrowed = pixels(fitting)
            check(active.intersect(borrowed).isNotEmpty())
            room.releasePet()
            check(borrowed.none { it.isRecycled })
            check((active - borrowed).all { it.isRecycled })
            fitting.draw(canvas, android.graphics.Paint(), android.graphics.RectF(0f, 0f, 300f, 300f), 0)
        } finally {
            TrialAppearance.show(null, false, 0L)
            room.releasePet()
            image.recycle()
            isolated.clearPreferences()
        }
    }

    @Test fun previewOnlyKeepsBorrowedCellsAndProtectsInFlightReads() {
        val frames = MotionSheetCache.Cells()
        val owner = MotionSheetCache.Use()
        val age = PetStage.BABY
        val preview = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val other = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        frames.read(age, owner, { it }) { listOf(preview, other, other) }
        frames.read(age, null, { it }) {
            owner.close()
            check(!preview.isRecycled && !other.isRecycled)
            listOf(preview)
        }
        check(!preview.isRecycled && other.isRecycled)
        preview.recycle()
    }

    @Test fun nightCompositionFinishesBeforeTheTreeIsReleased(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val art = Home3dArtwork.load(context, PetType.GINGER, emptySet())
            val backdrop = requireNotNull(art.backdrop)
            val tree = requireNotNull(art.catTree)
            val worker = async(start = CoroutineStart.UNDISPATCHED) { art.nightLayer() }
            art.releaseRoomImages()
            worker.await().recycle()
            check(backdrop.isRecycled && tree.isRecycled)
        }
    }

    @Test fun changingRoomsReleasesPrivateArtButKeepsBorrowedSheets(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12")
        // Before opening the fitting preview, exercise both orders of host teardown.
        for (stage in PetStage.entries) {
            val sailorPath = PatitoSailor.folder(stage) + "/marinero_patito_motion_v2.webp"
            val bloopPath = BloopIllusionist.folder(stage) + "/ilusionista_motion_v2.webp"
            val cell = if (stage == PetStage.BABY) 176 else 192
            val cold = MotionSheetCache.Use()
            val small = BloopSheet.desktop(context.assets, bloopPath, cell, 100, cold)
            check(small.width == 80 * 4)
            val full = MotionSheetCache.Use()
            val normal = BloopSheet.motion(context.assets, bloopPath, full)
            check(normal.width == cell * 4 && normal !== small)
            cold.close()
            check(small.isRecycled && !normal.isRecycled)
            full.close()
            check(normal.isRecycled)
            for (bloop in listOf(true, false)) for (homeFirst in listOf(true, false)) {
                val home = MotionSheetCache.Use()
                val desktop = MotionSheetCache.Use()
                try {
                    val atlas = if (bloop) BloopSheet.motion(context.assets, bloopPath, home)
                        else PatitoSailor.motion(context.assets, sailorPath, home)
                    val overlay = if (bloop) BloopSheet.desktop(context.assets, bloopPath, cell, 100, desktop)
                        else PatitoSailor.motion(context.assets, sailorPath, desktop)
                    check(overlay === atlas)
                    val first = if (homeFirst) home else desktop
                    first.close()
                    first.close()
                    check(!atlas.isRecycled)
                    (if (homeFirst) desktop else home).close()
                    check(atlas.isRecycled)
                } finally {
                    desktop.close()
                    home.close()
                }
            }
        }
        val cache = MotionSheetCache()
        val lease = MotionSheetCache.Use()
        val borrowed = cache.obtain("preview", lease) { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
        check(cache.obtain("preview", null) { error("duplicate decode") } === borrowed)
        lease.close()
        check(!borrowed.isRecycled)
        borrowed.recycle()
        val isolated = IsolatedHomeContext(context)
        withContext(Dispatchers.Main) {
            val room = HomeSceneView(isolated).apply {
                layout(0, 0, 850, 646)
                reviewSeed = 42
                reviewHour = 14
            }
            val canvasImage = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
            fun sheet(owner: Any): Bitmap {
                val frames = field(requireNotNull(field(owner, "sprites")), "frames") as List<*>
                return field(requireNotNull(frames.first()), "bitmap") as Bitmap
            }
            fun roomArt(): List<Bitmap> {
                val art = field(room, "art3d") as Home3dArtwork
                return listOfNotNull(art.backdrop, art.signature, art.decorationBitmap("ball"),
                    art.decorationBitmap("linen_bed"), art.decorationBitmap("ceramic_bowl"))
            }
            try {
                PatitoSailor.preview(true)
                BloopIllusionist.preview(true)
                for (stage in listOf(PetStage.ADULT, PetStage.BABY)) {
                    room.loadPet(PetType.PATITO, stage)
                    val sailor = field(room, "locomotion") as HomeLocomotion
                    check(sailor.sailor)
                    val motion = sheet(sailor)
                    val path = PatitoSailor.folder(stage) + "/marinero_patito_motion_v2.webp"
                    check(PatitoSailor.motion(context.assets, path) === motion)
                    val strip = sheet(requireNotNull(field(sailor, "restArtwork")))
                    val retired = roomArt() + strip
                    check(retired.size == 6 && retired.none { it.isRecycled || it === motion })
                    room.draw(Canvas(canvasImage))
                    room.loadPet(PetType.BLOOP, if (stage == PetStage.ADULT) PetStage.BABY else PetStage.ADULT)
                    check(retired.all { it.isRecycled } && !motion.isRecycled)
                    val bloop = field(room, "locomotion") as HomeLocomotion
                    val shared = requireNotNull(bloop.illusionSheet)
                    check(sheet(requireNotNull(field(bloop, "restArtwork"))) === shared)
                    val second = roomArt()
                    room.draw(Canvas(canvasImage))
                    room.releasePet()
                    room.releasePet()
                    check(second.all { it.isRecycled })
                    check(!shared.isRecycled && !motion.isRecycled)
                    Canvas(canvasImage).drawBitmap(shared, 0f, 0f, null)
                    Canvas(canvasImage).drawBitmap(motion, 0f, 0f, null)
                }
            } finally {
                room.releasePet()
                PatitoSailor.preview(false)
                BloopIllusionist.preview(false)
                canvasImage.recycle()
                isolated.clearPreferences()
            }
        }
    }

    private fun loadedIcons(panel: CareScenePanel): Int {
        val buttons = (field(panel, "buttons") as Map<*, *>).values.filterIsInstance<Button>()
        return buttons.count { field(it.compoundDrawables[1], "icon") != null }
    }

    @Test fun hiddenPanelRetainsNoToolsAndReopensAtBothStages(): Unit = runBlocking {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqaall12")
        for (pet in listOf(PetType.LUMI, PetType.GINGER)) for (stage in PetStage.entries) {
            check(PetGrowthStore(context).debugSetStage(pet, stage))
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { screen ->
                lateinit var panel: CareScenePanel
                screen.onActivity { activity ->
                    val factory = CareSceneViewModel.Factory(activity.application, pet, CareSceneOrigin.ROOM)
                    panel = CareScenePanel(activity).apply { visibility = View.GONE }
                    activity.setContentView(panel)
                    panel.bind(ViewModelProvider(activity, factory)[CareSceneViewModel::class.java])
                }
                withContext(Dispatchers.Main) {
                    val view = field(panel, "stage") as CareStageView
                    delay(200)
                    check(loadedIcons(panel) == 0 && field(panel, "loadJob") == null)
                    repeat(3) { cycle ->
                        panel.visibility = View.VISIBLE
                        panel.resumePresentation()
                        if (cycle != 1) withTimeout(8000) {
                            while (loadedIcons(panel) < CareSceneAction.entries.size || view.pack == null) delay(25)
                            check(view.pack?.stage == stage)
                        }
                        panel.pausePresentation()
                        panel.visibility = View.GONE
                        delay(200)
                        check(loadedIcons(panel) == 0 && view.pack == null)
                    }
                }
            }
        }
    }
}
