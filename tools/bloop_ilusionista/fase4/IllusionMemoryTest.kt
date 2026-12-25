package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.overlay.behavior.PetAlphaHitMask
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import com.pixelpals.app.feature.overlay.behavior.BloopBehavior
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class IllusionMemoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pet = PetType.BLOOP
    private val dir = File(context.cacheDir, "illusion").apply { mkdirs() }
    private val memory = File(dir, "memory.csv")
    private val touch = File(dir, "touch.csv")
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun field(owner: Any, name: String): Any = requireNotNull(
        owner.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(owner)
    )

    private fun bank(owner: Any, count: Int): Bitmap {
        val frames = field(field(owner, "sprites"), "frames") as List<*>
        check(frames.size == count)
        val bitmap = field(requireNotNull(frames.first()), "bitmap") as Bitmap
        check(frames.all { field(requireNotNull(it), "bitmap") === bitmap })
        return bitmap
    }

    private fun measure(stage: PetStage, name: String, bitmap: Bitmap) {
        check(bitmap.config == Bitmap.Config.ARGB_8888 && bitmap.hasAlpha())
        memory.appendText("$stage,$name,${bitmap.width},${bitmap.height},${bitmap.allocationByteCount}\n")
    }

    private fun original(stage: PetStage, name: String, sample: Int = 1): Bitmap {
        val age = if (stage == PetStage.BABY) "bebe" else "adulto"
        return instrumentation.context.assets.open("source/$name-$age.png").use {
            requireNotNull(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }))
        }
    }

    private fun checkTouch(stage: PetStage, motion: Bitmap, reference: Bitmap) {
        val folder = PetStageVisuals.assetFolder(pet, stage)
        val spec = context.assets.open("$folder/bloop_motion_v2.json").bufferedReader().use {
            PetAtlasSpec.fromJson(JSONObject(it.readText()))
        }
        check(spec.atlasPath.endsWith("ilusionista_motion_v2.webp"))
        val mask = PetAlphaHitMask.fromBitmap(motion, spec)
        val side = spec.frameWidth
        val field = if (stage == PetStage.BABY) 352 else 320
        val pad = (384 - field) / 2
        val old = IntArray(384 * 384)
        val current = IntArray(side * side)
        for (frame in 0..11) {
            reference.getPixels(old, 0, 384, frame % 4 * 384, frame / 4 * 384, 384, 384)
            motion.getPixels(current, 0, side, frame % 4 * side, frame / 4 * side, side, side)
            var intersection = 0
            var union = 0
            for (y in 0 until side) for (x in 0 until side) {
                val hit = mask.isOpaque(frame, x, y)
                check(hit == (current[y * side + x] ushr 24 >= 32))
                val before = old[((y + .5) * field / side + pad).toInt() * 384 + ((x + .5) * field / side + pad).toInt()] ushr 24 >= 32
                if (hit && before) intersection++
                if (hit || before) union++
            }
            val ratio = intersection.toDouble() / union
            val ankle = pad + mask.opaqueBottom(frame) * field.toDouble() / side
            val originalBottom = old.indexOfLast { it ushr 24 >= 32 } / 384 + 1
            touch.appendText("$stage,$frame,$ratio,$originalBottom,$ankle,${mask.byteCount}\n")
            check(ratio >= .96 && kotlin.math.abs(ankle - originalBottom) <= 3.0) { "$stage M$frame $ratio $ankle $originalBottom" }
        }
    }

    private fun compareRegion(full: Bitmap, part: Bitmap, y: Int) {
        val expected = IntArray(part.width)
        val actual = IntArray(part.width)
        var maxDelta = 0
        for (row in 0 until part.height) {
            full.getPixels(expected, 0, part.width, 0, row + y, part.width, 1)
            part.getPixels(actual, 0, part.width, 0, row, part.width, 1)
            for (x in expected.indices) {
                val a = expected[x]
                val b = actual[x]
                if (a == b) continue
                check(a ushr 24 == b ushr 24)
                for (shift in 0..16 step 8) {
                    val delta = kotlin.math.abs((a shr shift and 255) - (b shr shift and 255))
                    maxDelta = maxOf(maxDelta, delta * (a ushr 24) / 255)
                }
            }
        }
        check(maxDelta <= 2) { "Region color delta $maxDelta at y=$y" }
    }

    @Test fun allocationsAndDrawing(): Unit = runBlocking {
        check(context.packageName == "com.pixelpals.app.backupqailusion4")
        memory.writeText("stage,bank,width,height,allocationBytes\n")
        touch.writeText("stage,frame,intersectionOverUnion,oldBottom,newBottomAt384,maskBytes\n")
        for (stage in PetStage.entries) {
            withContext(Dispatchers.Main) {
                val bridge = TestPetBridge(context, pet, 160, PetArtworkScale.forPet(pet, stage), pet, stage)
                val window = PetArtworkScale.overlayWindowSize(pet, 160, stage)
                bridge.layout(0, 0, window, window)
                val actor = BloopBehavior(bridge, SeededPetRandom(12))
                try {
                    withTimeout(8000) { while (!actor.readyForInstinct) delay(25) }
                    val compact = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap")
                        .apply { isAccessible = true }.get(actor) as Bitmap
                    measure(stage, "small", compact)
                    check(compact.width == 512 && compact.height == 384)
                    val mask = BaseBehavior::class.java.getDeclaredField("spriteHitMask")
                        .apply { isAccessible = true }.get(actor) as PetAlphaHitMask
                    val grid = Bitmap.createBitmap(window * 4, window * 3, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(grid)
                    for (i in 0..11) {
                        val pixels = IntArray(128 * 128)
                        compact.getPixels(pixels, 0, 128, i%4*128, i/4*128, 128, 128)
                        check(pixels.indices.all { mask.isOpaque(i, it%128, it/128) == (pixels[it] ushr 24 >= 32) })
                        bridge.currentFrame = i
                        canvas.save()
                        canvas.translate((window * (i % 4)).toFloat(), (window * (i / 4)).toFloat())
                        actor.onDraw(canvas, window / 2f, window / 2f)
                        canvas.restore()
                    }
                    save(grid, "$stage-small")
                } finally { actor.destroy() }
            }
            val home = HomeLocomotion.load(context, pet, stage)
            val motion = bank(home, 12)
            val rest = bank(field(home, "restArtwork"), 3)
            val care = CarePoseLoader.load(context.assets, pet, stage)
            val cell = care.spec.atlas.frameWidth
            check(rest === motion)
            withContext(Dispatchers.Main) {
                val bridge = TestPetBridge(context, pet, 240, PetArtworkScale.forPet(pet, stage), pet, stage)
                val actor = BloopBehavior(bridge, SeededPetRandom(12))
                try {
                    withTimeout(8000) { while (!actor.readyForInstinct) delay(25) }
                    val sheet = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
                    check(sheet.get(actor) === motion)
                    val mask = BaseBehavior::class.java.getDeclaredField("spriteHitMask")
                        .apply { isAccessible = true }.get(actor) as PetAlphaHitMask
                    check(mask.opaqueBottom(0) > 128)
                } finally { actor.destroy() }
            }
            check(!motion.isRecycled)
            for (i in 0..7) {
                val homeFrame = original(stage, "legacy$i", 2)
                measure(stage, "oldHome$i", homeFrame)
                homeFrame.recycle()
                val raw = original(stage, "legacy$i")
                val desktop = Bitmap.createScaledBitmap(raw, 240, 240, true)
                measure(stage, "oldDesktop$i", desktop)
                desktop.recycle()
                val small = Bitmap.createScaledBitmap(raw, 160, 160, true)
                measure(stage, "legacySmall$i", small)
                small.recycle()
                raw.recycle()
            }
            measure(stage, "motion", motion)
            measure(stage, "panel", care.bitmap)
            val source = original(stage, "movimiento")
            measure(stage, "originalMotion", source)
            checkTouch(stage, motion, source)
            source.recycle()
            val poses = original(stage, "cuidados")
            measure(stage, "originalCare", poses)
            poses.recycle()
            for (action in CareSceneAction.entries) {
                val strip = CarePoseLoader.load(context.assets, pet, stage, action)
                check(strip.bitmap.height == cell * if (action == CareSceneAction.REST) 2 else 1)
                measure(stage, action.name, strip.bitmap)
                compareRegion(care.bitmap, strip.bitmap, strip.firstFrame / 4 * cell)
                strip.bitmap.recycle()
            }
            val sleep = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
            val motionState = CompanionMotion()
            motionState.settleWithoutMovement(true)
            repeat(40) { motionState.advanceScheduledRest(true, .1f) }
            home.draw(Canvas(sleep), paint, RectF(15f, 10f, 305f, 300f), motionState, false, null, 4f)
            save(sleep, "$stage-rest")
            captureAccelerated(stage, motion, care.bitmap)
        }
    }

    private fun save(bitmap: Bitmap, name: String) {
        File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun captureAccelerated(stage: PetStage, motion: Bitmap, care: Bitmap) {
        val done = CountDownLatch(1)
        var copied = -1
        val sheet = Bitmap.createBitmap(960, 1500, Bitmap.Config.ARGB_8888)
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val grid = object : View(activity) {
                    override fun onDraw(canvas: Canvas) {
                        check(canvas.isHardwareAccelerated)
                        canvas.drawColor(Color.rgb(37, 36, 54))
                        val scale = minOf(width / 960f, height / 1500f)
                        canvas.scale(scale, scale)
                        for (i in 0 until 36) {
                            val atlas = if (i < 12) motion else care
                            val id = if (i < 12) i else i - 12
                            val side = atlas.width / 4
                            val sx = id % 4 * side
                            val sy = id / 4 * side
                            val dx = i % 4 * 240
                            val dy = i / 4 * 166
                            canvas.drawBitmap(atlas, Rect(sx, sy, sx + side, sy + side),
                                Rect(dx + 40, dy + 3, dx + 200, dy + 163), paint)
                        }
                    }
                }
                activity.setContentView(grid)
                grid.post {
                    grid.viewTreeObserver.registerFrameCommitCallback {
                        val pos = IntArray(2)
                        grid.getLocationInWindow(pos)
                        val scale = minOf(grid.width / 960f, grid.height / 1500f)
                        val rect = Rect(pos[0], pos[1], pos[0] + (960 * scale).toInt(), pos[1] + (1500 * scale).toInt())
                        PixelCopy.request(activity.window, rect, sheet, { result ->
                            copied = result
                            done.countDown()
                        }, Handler(Looper.getMainLooper()))
                    }
                    grid.invalidate()
                }
            }
            check(done.await(10, TimeUnit.SECONDS) && copied == PixelCopy.SUCCESS) { "PixelCopy $copied" }
            save(sheet, "$stage-hardware")
        }
    }
}
