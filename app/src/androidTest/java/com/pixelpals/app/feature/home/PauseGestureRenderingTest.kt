package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.thermal.YukiThermalMemory
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PauseGestureRenderingTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val samples = listOf(.24f, .54f, .75f)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 16f
    }
    private fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
    private val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType)
        .apply { isAccessible = true }

    @Test fun activeGesturesYieldToHeatHuntingMotionSettingsAndCare() = review(85, "pauses.png")
    @Test fun tiredPetsUseTheGentleVersionOnBothSurfaces() = review(50, "gentle.png")

    private fun review(level: Int, filename: String): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1380, 1536, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff26253a.toInt())
        try {
            CompanionPreferences(context).apply {
                reducedMotion = false
                restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
            }
            withContext(Dispatchers.Main) {
                for ((i, pet) in pets.withIndex()) for ((j, stage) in PetStage.entries.withIndex()) {
                    canvas.save()
                    canvas.translate(0f, (2 * i + j) * 256f)
                    canvas.drawText("$pet · $stage     /     Inicio", 8f, 19f, paint)
                    canvas.drawText("Escritorio", 698f, 19f, paint)
                    home(pet, stage, level, canvas)
                    desktop(pet, stage, level, canvas)
                    canvas.restore()
                }
            }
        } finally {
            File(context.cacheDir, filename).outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sheet.recycle()
            context.clearPreferences()
        }
    }

    private fun sample(canvas: Canvas, index: Int, image: Bitmap, crop: Rect? = null) {
        val left = index * 230f
        canvas.drawBitmap(image, crop, RectF(left, 24f, left + 230f, 254f), paint)
    }

    private suspend fun home(pet: PetType, stage: PetStage, level: Int, canvas: Canvas) {
        val scene = HomeSceneView(context).apply {
            reviewSeed = 7
            reviewHour = 14
            temperatureReader = { 34f }
            energy = level
        }
        val room = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
        try {
            scene.loadPet(pet, stage)
            scene.layout(0, 0, 1000, 760)
            val actor = HomeSceneView::class.java.getDeclaredField("actor").apply { isAccessible = true }.get(scene) as RectF
            for (tick in 1..4000) {
                scene.advanceScene(32)
                if (scene.instinct?.gesture != null) break
            }
            val gesture = checkNotNull(scene.instinct?.gesture) { "$pet $stage energy=$level home" }
            assertEquals(level < 60, gesture.gentle)
            for ((i, phase) in samples.withIndex()) {
                for (tick in 1..220) {
                    if (gesture.progress >= phase) break
                    scene.advanceScene(16)
                    assertSame(gesture, scene.instinct?.gesture)
                }
                assertTrue(gesture.progress >= phase)
                scene.draw(Canvas(room))
                val x = (actor.centerX().toInt() - 170).coerceIn(0, 660)
                val y = (actor.centerY().toInt() - 170).coerceIn(0, 420)
                sample(canvas, i, room, Rect(x, y, x + 340, y + 340))
            }
            if (gesture.gentle) {
                repeat(24) { scene.advanceScene(32) }
                assertNull(scene.instinct?.gesture)
                return
            }
            when (pet) {
                PetType.YUKI -> {
                    scene.temperatureReader = { 42f }
                    HomeSceneView::class.java.getDeclaredField("nextTemperatureRead")
                        .apply { isAccessible = true }.setLong(scene, 0L)
                }
                PetType.TELA -> assertTrue(scene.huntFly())
                else -> scene.previewReducedMotion = true
            }
            scene.advanceScene(32)
            assertNull("$pet $stage home interrupted", scene.instinct?.gesture)
        } finally {
            scene.releasePet()
            room.recycle()
            YukiThermalMemory(context).update(34f)
        }
    }

    private suspend fun desktop(pet: PetType, stage: PetStage, level: Int, canvas: Canvas) {
        val view = context.replayDesktop(pet, stage, 192, SeededPetRandom(12))
        val side = PetArtworkScale.overlayWindowSize(pet, 192, stage)
        val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        try {
            view.layoutParams = WindowManager.LayoutParams().apply {
                width = side
                height = side
                x = 340
                y = view.bounds.floor - 24
            }
            view.layout(0, 0, side, side)
            view.draw(Canvas(tile))
            val actor = view.awaitInstinctActor()
            view.petStatus = TestPetBridge(context, pet).petStatus.copy(energy = level)
            view.hideBubble()
            view.onBatteryTemperatureChanged(34f)
            field("isAnimating").setBoolean(view, true)
            field("lastTimeGreetingCheckAt").setLong(view, System.currentTimeMillis())
            var cloud = false
            view.isCareCloudOpen = { cloud }
            val minutes = field("activeSecondsAccumulator")
            for (tick in 1..6000) {
                // A long simulated traverse must not record a real active minute.
                if (tick % 1200 == 0) minutes.setFloat(view, 0f)
                update.invoke(view, .032f)
                if (actor.instinctActive) {
                    assertNull(field("bubbleText").get(view))
                    break
                }
            }
            val gesture = checkNotNull(actor.pauseRoutine?.gesture) { "$pet $stage energy=$level desktop" }
            assertEquals(level < 60, gesture.gentle)
            val x = view.windowX
            val y = view.windowY
            val pixels = IntArray(side * side)
            val inset = (side - view.petSpriteSize) / 2
            val tileCanvas = Canvas(tile)
            var next = 0
            for (tick in 1..110) {
                assertSame(gesture, actor.pauseRoutine?.gesture)
                assertEquals(x, view.windowX)
                assertEquals(y, view.windowY)
                tile.eraseColor(Color.TRANSPARENT)
                view.draw(tileCanvas)
                tile.getPixels(pixels, 0, side, 0, 0, side, side)
                var visible = 0
                for (index in pixels.indices) {
                    if (Color.alpha(pixels[index]) < 8) continue
                    visible++
                    // At screen edges even the transparent window margin may be offscreen.
                    check(index % side in inset until side - inset && index / side in inset until side - inset) {
                        "$pet $stage energy=$level t=${gesture.progress} outside sprite at ${index % side},${index / side}"
                    }
                }
                assertTrue(visible > 250)
                if (next < samples.size && gesture.progress >= samples[next]) {
                    sample(canvas, next + 3, tile)
                    next++
                }
                if (gesture.progress >= .98f) break
                update.invoke(view, .032f)
            }
            assertEquals(samples.size, next)
            assertTrue(gesture.progress >= .98f)
            if (gesture.gentle) {
                repeat(3) { update.invoke(view, .032f) }
                assertFalse(actor.instinctActive)
                return
            }
            if (pet == PetType.YUKI) view.onBatteryTemperatureChanged(42f) else cloud = true
            update.invoke(view, .032f)
            assertFalse("$pet $stage desktop interrupted", actor.instinctActive)
        } finally {
            view.releaseReplay()
            tile.recycle()
        }
    }
}
