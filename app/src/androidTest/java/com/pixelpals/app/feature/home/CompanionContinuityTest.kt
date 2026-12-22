package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.GingerBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionContinuityTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun babyCareGapsPreserveAllOtherPoses(): Unit = runBlocking {
        val raw = context.assets.open("pets/ginger/baby/care_v1.png").use { BitmapFactory.decodeStream(it)!! }
        val clean = CarePoseLoader.load(context.assets, PetType.GINGER, PetStage.BABY).bitmap
        val frames = listOf(5, 8, 9, 11, 15, 20, 22)
        val sheet = Bitmap.createBitmap(7 * 200, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff242333.toInt())
        val before = IntArray(256 * 256)
        val after = IntArray(256 * 256)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        try {
            for (index in 0..23) {
                val x = index % 4 * 256
                val y = index / 4 * 256
                raw.getPixels(before, 0, 256, x, y, 256, 256)
                clean.getPixels(after, 0, 256, x, y, 256, 256)
                val col = frames.indexOf(index)
                if (col < 0) {
                    assertArrayEquals(before, after)
                    continue
                }
                var removed = 0
                if (index == 9) assertEquals(before[178 * 256 + 178], after[178 * 256 + 178])
                for (i in before.indices) {
                    if (before[i] == after[i]) continue
                    assertTrue(i % 256 in 147..192)
                    assertTrue(if (index == 5) i / 256 in 86..98 else i / 256 in 145..193)
                    assertTrue(after[i] ushr 24 <= before[i] ushr 24)
                    if (after[i] == 0) removed++
                }
                assertTrue("missing care gap $index", removed >= 30)
                for ((row, source) in listOf(raw, clean).withIndex()) {
                    canvas.drawBitmap(source, Rect(x, y, x + 256, y + 256),
                        Rect(0, 0, 200, 200).apply { offset(col * 200, row * 200) }, paint)
                }
            }
        } finally {
            save(sheet, "care-gaps")
            sheet.recycle()
            raw.recycle()
            clean.recycle()
        }
    }

    @Test fun catchMagicStarWithoutOpeningCare(): Unit = runBlocking {
        val isolated = IsolatedHomeContext(context)
        val sheet = Bitmap.createBitmap(1200, 912, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        try {
            CompanionPreferences(isolated).reducedMotion = false
            withContext(Dispatchers.Main) {
                for ((row, stage) in PetStage.entries.withIndex()) {
                    val scene = HomeSceneView(isolated).apply { reviewSeed = 42; layout(0, 0, 1000, 760) }
                    try {
                        var clicks = 0
                        scene.onPet = { clicks++ }
                        scene.loadPet(PetType.LUMI, stage)
                        var guard = 0
                        while (scene.expressionClip != "magic" && guard++ < 1000) scene.advanceScene(50)
                        assertEquals("magic", scene.expressionClip)
                        fun shot(column: Int) {
                            canvas.save()
                            canvas.translate(column * 600f, row * 456f)
                            canvas.scale(.6f, .6f)
                            scene.draw(canvas)
                            canvas.restore()
                        }
                        repeat(12) { scene.advanceScene(100) }
                        shot(0)
                        val target = requireNotNull(scene.star)
                        val x = target.x
                        val y = target.y
                        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                            val event = MotionEvent.obtain(0, 100, action, x, y, 0)
                            try { scene.onTouchEvent(event) } finally { event.recycle() }
                            scene.advanceScene(100)
                        }
                        repeat(2) { scene.advanceScene(100) }
                        shot(1)
                        assertNull(scene.star)
                        assertEquals(0, clicks)
                        scene.previewReducedMotion = true
                        scene.advanceScene(50)
                        assertNull(scene.star)
                        scene.performClick()
                        assertEquals(1, clicks)
                    } finally { scene.releasePet() }
                }
            }
        } finally {
            save(sheet, "lumi-star")
            sheet.recycle()
            isolated.clearPreferences()
        }
        assertTrue(LumiMagicPainter.intensity(.65f, 90, 100, false) > LumiMagicPainter.intensity(.65f, 90, 0, false))
        assertTrue(LumiMagicPainter.intensity(1f, 80, 90, true) < .3f)
    }

    @Test fun desktopGesturesKeepPawsPlantedAndRespectReducedMotion(): Unit = runBlocking {
        val sheet = Bitmap.createBitmap(1200, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(0xff242333.toInt())
        val base = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val frame = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
        try {
            withContext(Dispatchers.Main) {
                var row = 0
                for (pet in listOf(PetType.GINGER, PetType.CORGI)) for (stage in PetStage.entries) {
                    val bridge = TestPetBridge(context, pet, 200, overlayPetType = pet, petStage = stage)
                    bridge.getWindowParams().y = bridge.groundY
                    val dog = pet == PetType.CORGI
                    val behavior = if (dog) CorgiBehavior(bridge, SeededPetRandom(81)) else GingerBehavior(bridge, SeededPetRandom(81))
                    try {
                        withTimeout(12_000) {
                            while (loading.getBoolean(behavior)) delay(25)
                            if (!dog) {
                                val idle = GingerBehavior::class.java.getDeclaredField("idle").apply { isAccessible = true }
                                while (idle.get(behavior) == null) delay(25)
                            }
                        }
                        fun render(tile: Bitmap, column: Int) {
                            tile.eraseColor(0)
                            behavior.onDraw(Canvas(tile), 120f, 120f)
                            canvas.drawBitmap(tile, column * 240f, row * 240f, null)
                        }
                        if (dog) (behavior as CorgiBehavior).resumeAfterCare(false, false)
                        behavior.updateIdle(0f)
                        render(base, 0)
                        if (dog) {
                            behavior.updateIdle(.29f)
                            render(frame, 1)
                            assertFalse(base.sameAs(frame))
                            behavior.onCompanionReturn()
                            repeat(6) { behavior.updateIdle(.08f) }
                            render(frame, 2)
                            assertTrue((behavior as CorgiBehavior).isBowing)
                            assertEquals(if (bridge.petStage == PetStage.BABY) 2 else 0, bridge.currentFrame)
                            assertFalse(base.sameAs(frame))
                            repeat(34) { behavior.updateIdle(.08f) }
                            render(frame, 3)
                        } else {
                            behavior.updateIdle(.67f)
                            render(frame, 1)
                            assertFalse(base.sameAs(frame))
                            for (i in 1..5) {
                                behavior.reset()
                                behavior.updateIdle(if (i == 1) .24f else if (i == 5) .8f else .4f)
                                if (i == 2) assertEquals(16, bridge.currentFrame)
                                if (i == 1 || i == 3 || i == 5) {
                                    render(frame, (i + 3) / 2)
                                    assertFalse("missing gesture $i $stage", base.sameAs(frame))
                                }
                            }
                        }
                        behavior.advanceScheduledRestTransition(.01f, true)
                        render(frame, if (dog) 4 else 0)
                        assertTrue("reduced motion $pet $stage", base.sameAs(frame))
                        row++
                    } finally { behavior.destroy() }
                }
            }
        } finally {
            save(sheet, "desktop-gestures")
            sheet.recycle()
            base.recycle()
            frame.recycle()
        }
    }

    private fun save(sheet: Bitmap, name: String) {
        File(context.cacheDir, "$name.png").outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }
}
