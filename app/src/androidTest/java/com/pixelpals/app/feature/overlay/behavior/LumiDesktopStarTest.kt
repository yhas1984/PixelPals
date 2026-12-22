package com.pixelpals.app.feature.overlay.behavior

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.IsolatedHomeContext
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LumiDesktopStarTest {
    @Test fun catchingRepeatedStarsDoesNotOpenCareOrPreventDragging() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = IsolatedHomeContext(instrumentation.targetContext)
        val prefs = CompanionPreferences(context)
        prefs.reducedMotion = false
        prefs.restSchedule = prefs.restSchedule.copy(enabled = false, followDoNotDisturb = false)
        val side = 360
        val sheet = Bitmap.createBitmap(side * 3, side, Bitmap.Config.ARGB_8888)
        sheet.eraseColor(Color.rgb(38, 35, 57))
        val tile = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        lateinit var pet: PetView
        lateinit var behavior: LumiBehavior
        var opened = 0
        fun field(name: String) = PetView::class.java.getDeclaredField(name).apply { isAccessible = true }
        val update = PetView::class.java.getDeclaredMethod("update", Float::class.javaPrimitiveType).apply { isAccessible = true }
        instrumentation.runOnMainSync {
            pet = PetView(context, 1080, 2400, 288, PetType.LUMI)
            pet.layoutParams = WindowManager.LayoutParams().apply { width = side; height = side }
            pet.layout(0, 0, side, side)
            pet.onCareAffordance = { opened++ }
            pet.draw(Canvas(tile))
            behavior = field("behaviorLazy").get(pet) as LumiBehavior
        }
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            for (attempt in 0 until 80) {
                instrumentation.waitForIdleSync()
                if (!loading.getBoolean(behavior)) break
                Thread.sleep(50)
            }
            assertFalse(loading.getBoolean(behavior))
            instrumentation.runOnMainSync {
                pet.resumeAnimation()
                pet.hideBubble()
                val star = field("lumiStar").get(pet) as LumiDesktopStar
                fun advance(frames: Int) = repeat(frames) { update.invoke(pet, .05f) }
                fun draw(column: Int) {
                    tile.eraseColor(Color.TRANSPARENT)
                    pet.draw(Canvas(tile))
                    Canvas(sheet).drawBitmap(tile, side * column.toFloat(), 0f, null)
                }
                fun touch(action: Int, x: Float, y: Float) {
                    val event = MotionEvent.obtain(100, 145, action, x, y, 0)
                    try { assertTrue(pet.onTouchEvent(event)) } finally { event.recycle() }
                }
                behavior.onCompanionReturn()
                advance(5)
                draw(0)
                assertTrue("Autonomous magic should offer a star", star.visible)
                assertTrue(star.x > side / 2f)
                assertFalse(star.hits(side / 2f, side / 2f))
                assertTrue(pet.createAccessibilityNodeInfo().actionList.any { it.id == R.id.desktopCatchStar })
                touch(MotionEvent.ACTION_DOWN, star.x, star.y)
                touch(MotionEvent.ACTION_UP, star.x, star.y)
                assertFalse(star.visible)
                assertEquals(0, opened)
                advance(7)
                draw(1)
                assertFalse(star.visible)
                advance(11)
                draw(2)
                assertTrue(star.visible)
                assertTrue(star.x < side / 2f)
                assertTrue(pet.performAccessibilityAction(R.id.desktopCatchStar, null))
                assertFalse(star.visible)
                assertEquals(0, opened)
                behavior.reset()
                advance(1)
                behavior.onCompanionReturn()
                advance(2)
                tile.eraseColor(Color.TRANSPARENT)
                pet.draw(Canvas(tile))
                assertTrue(star.visible)
                touch(MotionEvent.ACTION_DOWN, star.x, star.y)
                touch(MotionEvent.ACTION_MOVE, star.x + 100f, star.y + 100f)
                assertEquals(PetState.DRAGGING, pet.state)
                assertFalse(star.visible)
                touch(MotionEvent.ACTION_CANCEL, star.x, star.y)
                assertEquals(0, opened)
                prefs.reducedMotion = true
                advance(1)
                pet.draw(Canvas(tile))
                assertFalse(star.visible)
                pet.performClick()
                assertEquals(1, opened)
            }
            File(context.cacheDir, "lumi-desktop-star.png").outputStream().use {
                check(sheet.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            instrumentation.runOnMainSync { pet.pauseAnimation(); behavior.destroy() }
            tile.recycle()
            sheet.recycle()
            context.clearPreferences()
        }
    }
}
