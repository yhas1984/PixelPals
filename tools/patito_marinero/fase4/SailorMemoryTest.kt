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

class SailorMemoryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val pet = PetType.PATITO
    private val dir = File(context.cacheDir, "sailor").apply { mkdirs() }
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

    private fun original(stage: PetStage, name: String): Bitmap {
        val age = if (stage == PetStage.BABY) "bebe" else "adulto"
        return instrumentation.context.assets.open("source/$name-$age.png").use {
            requireNotNull(BitmapFactory.decodeStream(it))
        }
    }

    private fun checkTouch(stage: PetStage, motion: Bitmap, reference: Bitmap) {
        val folder = PetStageVisuals.assetFolder(pet, stage)
        val spec = context.assets.open("$folder/patito_motion_v2.json").bufferedReader().use {
            PetAtlasSpec.fromJson(JSONObject(it.readText()))
        }
        check(spec.atlasPath.endsWith("marinero_patito_motion_v2.webp"))
        val mask = PetAlphaHitMask.fromBitmap(motion, spec)
        val side = spec.frameWidth
        val old = IntArray(256 * 256)
        val current = IntArray(side * side)
        for (frame in 0..15) {
            reference.getPixels(old, 0, 256, frame % 4 * 256, frame / 4 * 256, 256, 256)
            motion.getPixels(current, 0, side, frame % 4 * side, frame / 4 * side, side, side)
            var intersection = 0
            var union = 0
            for (y in 0 until side) for (x in 0 until side) {
                val hit = mask.isOpaque(frame, x, y)
                check(hit == (current[y * side + x] ushr 24 >= 32))
                val before = old[((y + .5) * 256 / side).toInt() * 256 + ((x + .5) * 256 / side).toInt()] ushr 24 >= 32
                if (hit && before) intersection++
                if (hit || before) union++
            }
            val ratio = intersection.toDouble() / union
            val ankle = mask.opaqueBottom(frame) * 256.0 / side
            val originalBottom = old.indexOfLast { it ushr 24 >= 32 } / 256 + 1
            touch.appendText("$stage,$frame,$ratio,$originalBottom,$ankle,${mask.byteCount}\n")
            check(ratio >= .97 && kotlin.math.abs(ankle - originalBottom) <= 2.0) { "$stage M$frame $ratio $ankle $originalBottom" }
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
        check(context.packageName == "com.pixelpals.app.backupqamarino4")
        memory.writeText("stage,bank,width,height,allocationBytes\n")
        touch.writeText("stage,frame,intersectionOverUnion,oldBottom,newBottomAt256,maskBytes\n")
        for (stage in PetStage.entries) {
            val home = HomeLocomotion.load(context, pet, stage)
            val motion = bank(home, 16)
            val rest = bank(field(home, "restArtwork"), 3)
            val care = CarePoseLoader.load(context.assets, pet, stage)
            val cell = care.spec.atlas.frameWidth
            check(rest.width == cell * 3 && rest.height == cell && motion.width == cell * 4)
            measure(stage, "motion", motion)
            measure(stage, "homeRest", rest)
            measure(stage, "panel", care.bitmap)
            compareRegion(care.bitmap, rest, 4 * cell)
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
                        for (i in 0 until 40) {
                            val atlas = if (i < 16) motion else care
                            val id = if (i < 16) i else i - 16
                            val side = atlas.width / 4
                            val sx = id % 4 * side
                            val sy = id / 4 * side
                            val dx = i % 5 * 192
                            val dy = i / 5 * 187
                            canvas.drawBitmap(atlas, Rect(sx, sy, sx + side, sy + side),
                                Rect(dx + 6, dy + 3, dx + 186, dy + 183), paint)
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
