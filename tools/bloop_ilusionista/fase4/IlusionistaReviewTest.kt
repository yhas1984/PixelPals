package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.pixelpals.app.core.motion.InstinctChapter
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.PetCare3dPreview
import com.pixelpals.app.feature.care.SpeciesCareRenderer
import com.pixelpals.app.feature.overlay.behavior.BloopBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Test

class IlusionistaReviewTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val pet = PetType.BLOOP
    private val size = 240

    private suspend fun baseline(stage: PetStage, side: Int, size: Int = this.size): Float = withContext(Dispatchers.Main) {
        val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
        bridge.layout(0, 0, side, side)
        val actor = BloopBehavior(bridge, SeededPetRandom(12))
        try {
            withTimeout(8000) {
                while (actor.careBaselineOffsetY == null) delay(25)
                checkNotNull(actor.careBaselineOffsetY)
            }
        } finally { actor.destroy() }
    }

    private fun checkWindow(panel: Bitmap, sample: String) {
        val width: Int = panel.width
        val height: Int = panel.height
        val row = IntArray(width)
        val column = IntArray(height)
        for (edge in 0..1) {
            panel.getPixels(row, 0, width, 0, edge * (height - 1), width, 1)
            panel.getPixels(column, 0, 1, edge * (width - 1), 0, 1, height)
            check(row.none { it ushr 24 >= 32 } && column.none { it ushr 24 >= 32 }) { "$sample edge=$edge" }
        }
    }

    @Test fun manualAndWindowSizes(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqailusion4")
        val dir = File(context.cacheDir, "illusion").apply { mkdirs() }
        val report = File(dir, "sizes.csv")
        report.writeText("stage,host,action,width,height,manual,completions,edgePixels\n")
        val renderer = SpeciesCareRenderer()
        renderer.bloop3d = checkNotNull(PetCare3dPreview.load(context, pet))
        for (stage in PetStage.entries) {
            val panelPack = CarePoseLoader.load(context.assets, pet, stage)
            for (sprite in listOf(0, 160, 320)) {
                val manual = sprite == 0
                val side = PetArtworkScale.overlayWindowSize(pet, sprite, stage)
                val width = if (manual) 640 else side
                val height = if (manual) 440 else side
                val floor = if (manual) null else baseline(stage, side, sprite)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                for (action in CareSceneAction.entries) {
                    val pack = if (manual) panelPack else CarePoseLoader.load(context.assets, pet, stage, action)
                    val mode = if (manual) CareSceneMode.MANUAL else CareSceneMode.AUTOMATIC
                    val scene = CareSceneController(action, mode, pack.spec.timings.getValue(action))
                    var completions = 0
                    var captured = false
                    repeat(80) { tick ->
                        if (!scene.hasContact) {
                            val target = renderer.getTarget(pack, scene, width.toFloat(), height.toFloat(), scene.animationMs, false)
                            check(target.x in 0f..1f && target.y in 0f..1f)
                            scene.movePointer(target.copy(x = target.x + if (tick % 2 == 0) .02f else -.02f),
                                target, action != CareSceneAction.PLAY || tick == 0)
                        }
                        if (scene.advance(100L)) completions++
                        bitmap.eraseColor(0)
                        renderer.draw(canvas, pack, scene, false, false,
                            desktopSize = if (manual) null else sprite, desktopBaselineOffsetY = floor)
                        checkWindow(bitmap, "$stage $width $action $tick")
                        if (!captured && scene.progress >= .4f) {
                            captured = true
                            File(dir, "$stage-$width-$action.png").outputStream().use {
                                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                            }
                        }
                    }
                    check(captured && completions == 1 && scene.isComplete && !scene.isCancelled)
                    val host = if (manual) "home" else "desktop"
                    report.appendText("$stage,$host,$action,$width,$height,$manual,$completions,0\n")
                    if (!manual) pack.bitmap.recycle()
                }
                bitmap.recycle()
            }
            panelPack.bitmap.recycle()
        }
    }

    @Test fun care(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqailusion4")
        val dir = File(context.cacheDir, "care").apply { mkdirs() }
        val report = File(dir, "samples.csv")
        report.writeText("stage,host,action,reduced,sample,timeMs,cell,edgePixels\n")
        val renderer = SpeciesCareRenderer()
        renderer.bloop3d = checkNotNull(PetCare3dPreview.load(context, pet))
        val frame = SpeciesCareRenderer::class.java.getDeclaredField("frame").apply { isAccessible = true }
        for (stage in PetStage.entries) {
            val full = CarePoseLoader.load(context.assets, pet, stage)
            try {
                val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
                val floor = baseline(stage, side)
                for (desktop in listOf(false, true)) {
                    val host = if (desktop) "desktop" else "home"
                    val w = if (desktop) side else 540
                    val h = if (desktop) side else 380
                    val panel = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val pixels = IntArray(w * h)
                    val canvas = Canvas(panel)
                    val seen = mutableSetOf<Int>()
                    for (action in CareSceneAction.entries) {
                        val pack = if (desktop) CarePoseLoader.load(context.assets, pet, stage, action) else full
                        for (reduced in listOf(false, true)) {
                            for (step in 0..40 step (if (reduced) 20 else 1)) {
                                val scene = CareSceneController(action, CareSceneMode.AUTOMATIC, pack.spec.timings.getValue(action))
                                val ms = scene.timing.durationMs * step / 40
                                scene.advance(ms)
                                panel.eraseColor(0)
                                renderer.draw(canvas, pack, scene, reduced, false,
                                    desktopSize = if (desktop) size else null,
                                    desktopBaselineOffsetY = if (desktop) floor else null)
                                val cell = frame.getInt(renderer)
                                check((cell - pack.firstFrame) in 0 until 4 * (pack.bitmap.height / pack.spec.atlas.frameHeight))
                                if (!reduced) seen.add(cell)
                                panel.getPixels(pixels, 0, w, 0, 0, w, h)
                                val edge = pixels.indices.count { i ->
                                    (i < w || i >= w * (h - 1) || i % w == 0 || i % w == w - 1) && pixels[i] ushr 24 >= 32
                                }
                                check(edge == 0) { "$stage $host $action t=$ms touches edge ($edge pixels)" }
                                check(pixels.any { it ushr 24 > 200 })
                                report.appendText("$stage,$host,$action,$reduced,$step,$ms,$cell,$edge\n")
                                if (!reduced) File(dir, "$stage-$host-$action-${step.toString().padStart(2, '0')}.png")
                                    .outputStream().use { check(panel.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                            }
                        }
                        if (desktop) pack.bitmap.recycle()
                    }
                    panel.recycle()
                    check(seen.size == 24) { "$stage $host missing ${(0..23).toSet() - seen}" }
                }
            } finally { full.bitmap.recycle() }
        }
    }
    @Test fun magic(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqailusion4")
        val dir = File(context.cacheDir, "magic").apply { mkdirs() }
        val csv = File(dir, "flight.csv")
        csv.writeText("stage,sequence,host,tick,frame,alpha,visible,edge\n")
        for (stage in PetStage.entries) {
            val room = HomeLocomotion.load(context, pet, stage)
            val side = PetArtworkScale.overlayWindowSize(pet, size, stage)
            val span = 290f * PetArtworkScale.growthScale(pet, stage)
            val dest = RectF(220f - span / 2, 326f - span, 220f + span / 2, 326f)
            val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            withContext(Dispatchers.Main) {
                val bridge = TestPetBridge(context, pet, size, PetArtworkScale.forPet(pet, stage), pet, stage)
                bridge.layout(0, 0, side, side)
                val actor = BloopBehavior(bridge, SeededPetRandom(12))
                val panel = Bitmap.createBitmap(440, 380, Bitmap.Config.ARGB_8888)
                val window = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                val pixels = IntArray(440 * 380)
                fun capture(seq: String, host: String, tick: Int, bitmap: Bitmap) {
                    val w = bitmap.width
                    val h = bitmap.height
                    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
                    var edge = 0
                    var solid = 0
                    for (i in 0 until w*h) if (pixels[i] ushr 24 >= 32) {
                        solid++
                        if (i < w || i >= (h - 1)*w || i%w == 0 || i%w == w-1) edge++
                    }
                    val key = "$stage-$seq-$host-" + tick.toString().padStart(3, '0')
                    csv.appendText("$stage,$seq,$host,$tick,${bridge.currentFrame},${bridge.animAlpha},$solid,$edge\n")
                    File(dir,"$key.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                    if (bridge.animAlpha == 0f) check(solid == 0) { "Residuo $key" }
                    if (bridge.animAlpha > .5f) check(solid > 200) { "Vacío $key" }
                }
                try {
                    withTimeout(8000) { while (!actor.readyForInstinct) delay(25) }
                    for (ritual in listOf(false,true)) {
                        val seq = if (ritual) "heart" else "peek"
                        check(actor.tryStartInstinct(if (ritual) null else InstinctChapter.CONFIDENCE, ritual))
                        var tick = 0
                        val seen = mutableSetOf<Int>()
                        while (actor.instinctActive && tick < 120) {
                            actor.updateIdle(.05f)
                            val gesture = actor.gesture ?: break
                            seen.add(gesture.frame)
                            check(gesture.frame == bridge.currentFrame)
                            panel.eraseColor(0)
                            room.drawFlight(Canvas(panel), brush, dest, gesture)
                            capture(seq,"home",tick,panel)
                            window.eraseColor(0)
                            actor.onDraw(Canvas(window),side/2f,side/2f)
                            capture(seq,"desktop",tick,window)
                            tick++
                            if (tick%12 == 0) delay(2)
                        }
                        check(actor.flightCompleted && !actor.instinctActive)
                        check(if (ritual) seen.containsAll(listOf(1,5,3)) else 6 in seen)
                    }
                    val seen = mutableSetOf<Int>()
                    var hidden = 0
                    repeat(300) { tick ->
                        actor.updateIdle(.05f)
                        if (tick >= 135) {
                            window.eraseColor(0)
                            actor.onDraw(Canvas(window),side/2f,side/2f)
                            capture("prank","desktop",tick-135,window)
                            seen.add(bridge.currentFrame)
                            if (bridge.animAlpha == 0f) hidden++
                            if (tick%15 == 0) delay(2)
                        }
                    }
                    check(hidden > 0 && seen.containsAll(listOf(0,1,6,2,3,5))) { "$stage $seen hidden=$hidden" }
                } finally {
                    actor.destroy()
                    panel.recycle()
                    window.recycle()
                }
            }
        }
        check(csv.readLines().drop(1).all { it.endsWith(",0") }) { "Magia en el borde" }
    }
}
