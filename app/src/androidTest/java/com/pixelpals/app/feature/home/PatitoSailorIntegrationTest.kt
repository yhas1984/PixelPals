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
import com.pixelpals.app.core.visuals.PatitoSailor
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.evolution.EvolutionCopy
import com.pixelpals.app.feature.evolution.EvolutionCutsceneView
import com.pixelpals.app.feature.evolution.EvolutionSpritesLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.DuckBehavior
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
class PatitoSailorIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.PATITO
    private val output = File(context.cacheDir, "integration")

    @Before fun isolate() {
        assumeTrue(context.packageName == "com.pixelpals.app.backupqamarino5")
        output.mkdirs()
    }

    private fun save(bitmap: Bitmap, id: String) {
        File(output, "$id.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun hiddenPanelDefersCareSheet(): Unit = runBlocking {
        val growth = PetGrowthStore(context)
        val report = File(output, "panel.csv")
        report.writeText("stage,hiddenJob,openBytes,closedPack\n")
        PatitoSailor.preview(true)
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
                        check(pack.stage == age && PatitoSailor.owns(pack.spec.atlas.atlasPath))
                        panel.pausePresentation()
                        panel.visibility = View.GONE
                        check(stage.pack == null && job.get(panel) == null)
                        report.appendText("$age,false,${pack.bitmap.allocationByteCount},false\n")
                    }
                }
            }
        } finally { PatitoSailor.preview(false) }
    }

    @Test fun evolveWithBothStages(): Unit = runBlocking {
        val growth = PetGrowthStore(context)
        check(growth.debugSetStage(pet, PetStage.BABY))
        PatitoSailor.preview(true)
        try {
            val art = EvolutionSpritesLoader.load(context, pet)
            check(art.baby.width == 384 && art.adult.width == 384 && !art.baby.sameAs(art.adult))
            check(HomeLocomotion.load(context, pet).sailor)
            withContext(Dispatchers.Main) {
                val view = EvolutionCutsceneView(context, EvolutionCopy.create(context, "Patito"))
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
            check(growth.completeEvolution(pet) && !growth.completeEvolution(pet))
            val care = CarePoseLoader.load(context.assets, pet)
            check(care.stage == PetStage.ADULT && PatitoSailor.owns(care.spec.atlas.atlasPath))
            check(HomeLocomotion.load(context, pet).sailor)
            File(output, "growth.csv").writeText("babyBytes,adultBytes,stage\n${art.baby.allocationByteCount},${art.adult.allocationByteCount},${care.stage}\n")
            care.bitmap.recycle()
            PatitoSailor.preview(false)
            val plain = EvolutionSpritesLoader.load(context, pet)
            check(!plain.baby.sameAs(art.baby) && !plain.adult.sameAs(art.adult))
        } finally { PatitoSailor.preview(false) }
    }

    @Test fun switchAndFly(): Unit = runBlocking {
        val report = File(output, "flight.csv")
        report.writeText("stage,host,frames,maxLift,sharedBytes\n")
        try {
            withContext(Dispatchers.Main) {
                for (stage in PetStage.entries) {
                    PatitoSailor.preview(true)
                    check(!PatitoSailor.selected(PetType.CORGI))
                    val room = HomeSceneView(context).apply {
                        layout(0, 0, 850, 646)
                        reviewSeed = 42
                        reviewHour = 14
                        temperatureReader = { 25f }
                    }
                    try {
                        room.loadPet(pet, stage)
                        val home = room.javaClass.getDeclaredField("locomotion").apply { isAccessible = true }.get(room) as HomeLocomotion
                        check(home.sailor)
                        val atlas = sharedSheet(home)
                        captureRoom(room, stage, report, atlas)
                        captureDesktop(stage, report, atlas)
                        check(!atlas.isRecycled)
                        PatitoSailor.preview(false)
                        room.loadPet(pet, stage)
                        val plain = room.javaClass.getDeclaredField("locomotion").apply { isAccessible = true }.get(room) as HomeLocomotion
                        check(!plain.sailor && sharedSheet(plain) !== atlas && !atlas.isRecycled)
                        val care = CarePoseLoader.load(context.assets, pet, stage)
                        check(!PatitoSailor.owns(care.spec.atlas.atlasPath))
                        care.bitmap.recycle()
                        val base = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
                        room.draw(Canvas(base))
                        save(base, "$stage-plain")
                        PatitoSailor.preview(true)
                        check(sharedSheet(HomeLocomotion.load(context, pet, stage)) === atlas)
                    } finally { room.releasePet() }
                }
            }
        } finally { PatitoSailor.preview(false) }
    }

    private fun sharedSheet(home: HomeLocomotion): Bitmap {
        fun read(owner: Any, name: String): Any = owner.javaClass.getDeclaredField(name).apply {
            isAccessible = true
        }.get(owner)!!
        val frames = read(read(home, "sprites"), "frames") as List<*>
        return read(frames.first()!!, "bitmap") as Bitmap
    }

    private fun captureRoom(room: HomeSceneView, stage: PetStage, report: File, atlas: Bitmap) {
        val seen = linkedSetOf<Int>()
        var lift = 0f
        val scene = Bitmap.createBitmap(850, 646, Bitmap.Config.ARGB_8888)
        room.draw(Canvas(scene))
        save(scene, "$stage-home")
        for (tick in 1..9000) {
            room.advanceScene(32)
            val hop = room.instinct?.hop ?: continue
            lift = maxOf(lift, hop.lift)
            if (seen.add(hop.frame)) {
                room.draw(Canvas(scene))
                save(scene, "$stage-home-${hop.frame}")
            }
            if (lift > 0f && hop.frame == 8 && 7 in seen) break
        }
        check(lift > 0f && seen.containsAll(listOf(8, 4, 9, 6, 7))) { "$stage home $seen $lift" }
        report.appendText("$stage,home,${seen.joinToString("-")},$lift,${atlas.allocationByteCount}\n")
        scene.recycle()
    }

    private suspend fun captureDesktop(stage: PetStage, report: File, atlas: Bitmap) {
        val size = 240
        val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = DuckBehavior(bridge, SeededPetRandom(12))
        val buffer = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            withTimeout(8000) { while (actor.careBaselineOffsetY == null) delay(25) }
            val field = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
            check(field.get(actor) === atlas)
            for (tick in 1..800) {
                actor.updateIdle(.032f)
                if (actor.tryStartInstinct()) break
            }
            check(actor.instinctActive)
            val seen = linkedSetOf<Int>()
            var lift = 0
            for (tick in 1..120) {
                actor.updateIdle(.032f)
                lift = maxOf(lift, bridge.groundY - bridge.windowY)
                if (seen.add(bridge.currentFrame)) {
                    buffer.eraseColor(0)
                    actor.onDraw(Canvas(buffer), side / 2f, side / 2f)
                    var opaque = 0
                    var hits = 0
                    for (y in 0 until side step 3) for (x in 0 until side step 3) {
                        if (buffer.getPixel(x, y) ushr 24 < 180) continue
                        opaque++
                        if (actor.hitTest(x + .5f, y + .5f, side, side) == true) hits++
                    }
                    check(opaque > 300 && hits >= opaque * .97) { "$stage ${bridge.currentFrame} $hits/$opaque" }
                    save(buffer, "$stage-desktop-${bridge.currentFrame}")
                }
                if (!actor.instinctActive) break
            }
            check(lift > 0 && !actor.instinctActive && bridge.windowY == bridge.groundY)
            check(seen.containsAll(listOf(8, 4, 9, 6, 7))) { "$stage desktop $seen" }
            report.appendText("$stage,desktop,${seen.joinToString("-")},$lift,${atlas.allocationByteCount}\n")
            BaseBehavior.trimMemoryCaches()
        } finally {
            actor.destroy()
            buffer.recycle()
        }
    }
}
