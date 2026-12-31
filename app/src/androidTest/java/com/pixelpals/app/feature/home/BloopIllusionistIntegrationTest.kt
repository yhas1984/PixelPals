package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.feature.care.CareScenePanel
import com.pixelpals.app.feature.care.CareSceneViewModel
import com.pixelpals.app.feature.care.CareStageView
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.visuals.BloopIceCream
import com.pixelpals.app.core.visuals.BloopWardrobe
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.BloopBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Only the disposable build may change growth and wardrobe state. */
class BloopIllusionistIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.BLOOP
    private val collection = context.packageName == "com.pixelpals.app.backupqacollection2" &&
        InstrumentationRegistry.getArguments().getString("disposablePackage") == context.packageName
    private val garment = if (collection) BloopIceCream else BloopIllusionist
    private val output = File(context.cacheDir, "integration")

    @Before fun isolate() {
        assumeTrue(collection || context.packageName == "com.pixelpals.app.backupqailusion5")
        if (collection) BloopWardrobe.active(pet)?.saveSelection(false)
        output.mkdirs()
    }

    private fun save(bitmap: Bitmap, id: String) {
        File(output, "$id.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun hiddenPanelDefersCareSheet(): Unit = runBlocking {
        val growth = PetGrowthStore(context)
        val report = File(output, "panel.csv")
        report.writeText("stage,hiddenJob,openBytes,closedPack\n")
        garment.preview(true)
        try {
            ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
                for (age in PetStage.entries) {
                    check(growth.debugSetStage(pet, age))
                    lateinit var panel: CareScenePanel
                    lateinit var stage: CareStageView
                    val job = CareScenePanel::class.java.getDeclaredField("loadJob").apply { isAccessible = true }
                    scenario.onActivity { activity ->
                        val factory = CareSceneViewModel.Factory(activity.application, pet, CareSceneOrigin.ROOM)
                        val model = ViewModelProvider(activity, factory).get(CareSceneViewModel::class.java)
                        panel = CareScenePanel(activity).apply { visibility = View.GONE }
                        activity.setContentView(panel)
                        panel.bind(model)
                        stage = panel.javaClass.getDeclaredField("stage").apply { isAccessible = true }.get(panel) as CareStageView
                        check(panel.isAttachedToWindow && job.get(panel) == null && stage.pack == null)
                        panel.visibility = View.VISIBLE
                        panel.resumePresentation()
                    }
                    withContext(Dispatchers.Main) {
                        withTimeout(8000) { while (stage.pack == null) delay(20) }
                        val pack = checkNotNull(stage.pack)
                        check(pack.stage == age && garment.owns(pack.spec.atlas.atlasPath))
                        panel.pausePresentation()
                        panel.visibility = View.GONE
                        check(stage.pack == null && job.get(panel) == null)
                        report.appendText("$age,false,${pack.bitmap.allocationByteCount},false\n")
                    }
                }
            }
        } finally { garment.preview(false) }
    }

    @Test fun evolveWithBothStages(): Unit = runBlocking {
        val growth = PetGrowthStore(context)
        check(growth.debugSetStage(pet, PetStage.BABY))
        garment.preview(true)
        try {
            val art = EvolutionSpritesLoader.load(context, pet)
            check(art.baby.width == 384 && art.adult.width == 384 && !art.baby.sameAs(art.adult))
            check(HomeLocomotion.load(context, pet).illusionist)
            withContext(Dispatchers.Main) {
                val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Bloop"))
                view.layout(0, 0, 720, 1160)
                view.setSprites(art.baby, art.adult)
                val elapsed = view.javaClass.getDeclaredField("elapsedBeforeMs").apply { isAccessible = true }
                val reduced = view.javaClass.getDeclaredField("reducedMotion").apply { isAccessible = true }.getBoolean(view)
                val times = if (reduced) listOf(400L, 750L, 2500L) else listOf(900L, 3700L, 8850L)
                times.forEachIndexed { index, time ->
                    elapsed.setLong(view, time)
                    val bitmap = Bitmap.createBitmap(720, 1160, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    save(bitmap, "evolution-$index")
                    bitmap.recycle()
                }
            }
            garment.restore(context)
            check(garment.selected(pet))
            check(growth.completeEvolution(pet) && !growth.completeEvolution(pet))
            val care = CarePoseLoader.load(context.assets, pet)
            check(care.stage == PetStage.ADULT && garment.owns(care.spec.atlas.atlasPath))
            check(HomeLocomotion.load(context, pet).illusionist)
            File(output, "growth.csv").writeText("babyBytes,adultBytes,stage\n${art.baby.allocationByteCount},${art.adult.allocationByteCount},${care.stage}\n")
            care.bitmap.recycle()
            garment.preview(false)
            val plain = EvolutionSpritesLoader.load(context, pet)
            check(!plain.baby.sameAs(art.baby) && !plain.adult.sameAs(art.adult))
        } finally { garment.preview(false) }
    }

    @Test fun switchAndFly(): Unit = runBlocking {
        val report = File(output, "switch.csv")
        report.writeText("stage,frame,opaque,hits,sharedBytes\n")
        try {
            withContext(Dispatchers.Main) {
                for (stage in PetStage.entries) {
                    garment.preview(true)
                    check(!garment.selected(PetType.CORGI))
                    val room = HomeSceneView(context).apply {
                        layout(0, 0, 850, 646)
                        reviewSeed = 42
                        reviewHour = 14
                        temperatureReader = { 25f }
                    }
                    try {
                        room.loadPet(pet, stage)
                        val home = room.javaClass.getDeclaredField("locomotion").apply { isAccessible = true }.get(room) as HomeLocomotion
                        check(home.ghostOutfit === garment)
                        val atlas: Bitmap = requireNotNull(home.illusionSheet)
                        captureRoom(room, stage)
                        captureDesktop(stage, report, atlas)
                        check(!atlas.isRecycled)
                        garment.preview(false)
                        room.loadPet(pet, stage)
                        val plain = room.javaClass.getDeclaredField("locomotion").apply { isAccessible = true }.get(room) as HomeLocomotion
                        check(!plain.illusionist && plain.illusionSheet == null && !atlas.isRecycled)
                        val care = CarePoseLoader.load(context.assets, pet, stage)
                        check(!garment.owns(care.spec.atlas.atlasPath))
                        care.bitmap.recycle()
                        val base = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
                        room.draw(Canvas(base))
                        save(base, "$stage-plain")
                        base.recycle()
                        captureDesktop(stage, report, null)
                        garment.preview(true)
                        check(HomeLocomotion.load(context, pet, stage).illusionSheet === atlas)
                    } finally { room.releasePet() }
                }
            }
        } finally { garment.preview(false) }
    }


    private fun captureRoom(room: HomeSceneView, stage: PetStage): Unit {
        val scene: Bitmap = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
        room.draw(Canvas(scene))
        save(scene, "$stage-home")
        scene.recycle()
    }

    private suspend fun captureDesktop(stage: PetStage, report: File, atlas: Bitmap?): Unit {
        val size: Int = 240
        val side: Int = PetArtworkScale.overlayWindowSize(pet, size, stage)
        val bridge: TestPetBridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor: BloopBehavior = BloopBehavior(bridge, SeededPetRandom(12))
        val buffer: Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            withTimeout(8000) { while (!actor.readyForInstinct) delay(25) }
            val field = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
            check(field.get(actor) === atlas)
            if (atlas == null) {
                actor.onDraw(Canvas(buffer), side / 2f, side / 2f)
                check(buffer.getPixel(side / 2, side / 2) ushr 24 > 0)
                save(buffer, "$stage-desktop-plain")
                return
            }
            for (frame in 0..11) {
                bridge.currentFrame = frame
                buffer.eraseColor(0)
                actor.onDraw(Canvas(buffer), side / 2f, side / 2f)
                var opaque: Int = 0
                var hits: Int = 0
                for (y in 0 until side step 2) for (x in 0 until side step 2) {
                    if (buffer.getPixel(x, y) ushr 24 < 180) continue
                    opaque++
                    if (actor.hitTest(x + .5f, y + .5f, side, side) == true) hits++
                }
                check(opaque > 150 && hits >= opaque * .97) { "$stage $frame $hits/$opaque" }
                check(actor.hitTest(0f, 0f, side, side) == false)
                report.appendText("$stage,$frame,$opaque,$hits,${atlas.allocationByteCount}\n")
                if (frame == 0) save(buffer, "$stage-desktop")
            }
            if (collection) {
                val seen = mutableSetOf<Int>()
                for (tick in 1..660) {
                    actor.updateIdle(1f / 30)
                    val frame = bridge.currentFrame
                    if (frame == 6 && bridge.animAlpha > 0f) continue
                    if (!seen.add(frame)) continue
                    buffer.eraseColor(0)
                    actor.onDraw(Canvas(buffer), side / 2f, side / 2f)
                    if (frame == 6) {
                        val pixels = IntArray(side * side)
                        buffer.getPixels(pixels, 0, side, 0, 0, side, side)
                        check(pixels.all { it ushr 24 == 0 }) { "$stage left pixels behind while hidden" }
                    }
                    save(buffer, "$stage-ghost-$frame")
                }
                check(seen.containsAll(listOf(1, 2, 3, 5, 6))) { "$stage routine $seen" }
            }
            BaseBehavior.trimMemoryCaches()
        } finally {
            actor.destroy()
            buffer.recycle()
        }
    }
}
