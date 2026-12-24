package com.pixelpals.app.feature.care

import android.view.MotionEvent
import android.view.View
import android.view.WindowManager.LayoutParams
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.CompanionSettingsActivity
import com.pixelpals.app.core.care.scene.CarePoint
import com.pixelpals.app.core.care.scene.CorgiFetchMotion
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.IsolatedHomeContext
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DesktopToyWindowTest {
    @Test fun onlyFreePropsAcceptInputAndBothCloseAfterAnInterruption() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val context = IsolatedHomeContext(activity)
                val windows = CareCloudWindowTest.PanelWindows(activity)
                val ball = CorgiFetchBallOverlay(context, windows, 240)
                val yarn = GingerYarnBallOverlay(context, windows, 240)
                val fetch = CorgiFetchFrame(CarePoint(300f, 600f), CarePoint(400f, 600f), null, false, 0f)
                val roll = GingerYarnDesktopFrame(300f, 600f, 500f, 700f, 0f, false)
                fun View.touchable(): Boolean =
                    (layoutParams as LayoutParams).flags and LayoutParams.FLAG_NOT_TOUCHABLE == 0
                try {
                    CompanionPreferences(context).reducedMotion = false
                    assertTrue(ball.render(fetch))
                    assertTrue(yarn.render(roll))
                    assertTrue(windows.added.all { it.touchable() && it.isClickable })
                    assertEquals(72, windows.added.first().layoutParams.width)
                    assertEquals(96, windows.added.last().layoutParams.width)
                    assertTrue(ball.render(fetch.copy(bounceScale = 0f)))
                    assertFalse(windows.added.first().touchable())
                    assertTrue(windows.added.last().touchable())
                    assertTrue(yarn.render(roll.copy(bounceScale = 0f)))
                    assertFalse(windows.added.last().touchable())
                } finally {
                    ball.close()
                    yarn.close()
                    context.clearPreferences()
                }
                assertTrue(windows.added.all { it.parent == null })
            }
        }
    }

    private fun View.send(action: Int, x: Float = 50f) {
        val event = MotionEvent.obtain(0, 40, action, x, 50f, 0)
        try { dispatchTouchEvent(event) } finally { event.recycle() }
    }

    @Test fun rollingYarnFitsItsTouchWindowAtBothSizes() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                for (sprite in listOf(168, 240)) {
                    val windows = CareCloudWindowTest.PanelWindows(activity)
                    val yarn = GingerYarnBallOverlay(activity, windows, sprite)
                    try {
                        for (angle in 0 until 360 step 15) {
                            assertTrue(yarn.render(GingerYarnDesktopFrame(300f, 600f, 500f, 700f, angle.toFloat(), false)))
                            val toy = windows.added.single()
                            val size = toy.layoutParams.width
                            toy.layout(0, 0, size, size)
                            val image = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
                            toy.draw(android.graphics.Canvas(image))
                            assertTrue(image.getPixel(size / 2, size / 2) ushr 24 > 128)
                            for (i in 0 until size) {
                                assertEquals(0, (image.getPixel(0, i) or image.getPixel(size - 1, i) or
                                    image.getPixel(i, 0) or image.getPixel(i, size - 1)) ushr 24)
                            }
                            image.recycle()
                        }
                    } finally {
                        yarn.close()
                    }
                }
            }
        }
    }

    @Test fun onlyTapsOnAnActiveVisibleToyLiftItsOwnWindow() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val context = IsolatedHomeContext(activity)
                val preferences = CompanionPreferences(context)
                val windows = CareCloudWindowTest.PanelWindows(activity)
                val view = View(context)
                var now = 0L
                val toy = DesktopToyWindow(windows, view, 100, 40f) { now }
                fun render(x: Float = 350f, scale: Float = 1f, alpha: Float = .8f): LayoutParams {
                    assertTrue(toy.render(x, 650f, alpha, scale))
                    return view.layoutParams as LayoutParams
                }
                fun touchable(params: LayoutParams) = params.flags and LayoutParams.FLAG_NOT_TOUCHABLE == 0
                try {
                    preferences.reducedMotion = false
                    val flags = render().flags
                    assertTrue(flags and LayoutParams.FLAG_NOT_FOCUSABLE != 0)
                    assertTrue(flags and LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
                    assertTrue(touchable(render()))
                    view.send(MotionEvent.ACTION_DOWN)
                    render(x = 520f)
                    view.send(MotionEvent.ACTION_UP)
                    now += 170L
                    val peak = render(x = 550f)
                    assertEquals(500, peak.x)
                    assertEquals(560, peak.y)
                    view.performClick()
                    now += 170L
                    assertEquals(600, render().y)
                    view.send(MotionEvent.ACTION_DOWN)
                    view.send(MotionEvent.ACTION_MOVE, 220f)
                    view.send(MotionEvent.ACTION_UP)
                    now += 170L
                    assertEquals(600, render().y)
                    view.send(MotionEvent.ACTION_DOWN)
                    view.send(MotionEvent.ACTION_CANCEL)
                    view.send(MotionEvent.ACTION_UP)
                    now += 170L
                    assertEquals(600, render().y)
                    assertFalse(touchable(render(scale = 0f)))
                    assertFalse(touchable(render(alpha = 0f)))
                    preferences.reducedMotion = true
                    assertFalse(touchable(render()))
                    preferences.reducedMotion = false
                    assertTrue(touchable(render()))
                    view.performClick()
                    toy.close()
                    now += 170L
                    assertEquals(600, render().y)
                    assertEquals(2, windows.added.size)
                } finally {
                    toy.close()
                    context.clearPreferences()
                }
                assertNull(view.parent)
            }
        }
    }

    @Test fun theFetchBallCannotBounceOutOfCorgisMouthOrDuringFade() {
        val point = CarePoint(.5f, .5f)
        val anchors = CarePoseAnchors(point, point, point, point)
        for (reduced in listOf(false, true)) {
            val plan = CorgiFetchMotion.createPlan(CarePoint(50f, 650f), PetBounds(0, 700, 0, 650),
                240, false, reduced)
            fun scale(ms: Long) = CorgiFetchFrame.fromPose(plan, CorgiFetchMotion.getPose(plan, ms), anchors).bounceScale
            assertEquals(if (reduced) 0f else 1f, scale(100))
            assertEquals(0f, scale(plan.catchMs))
            assertEquals(0f, scale(plan.catchMs + 380))
            assertEquals(if (reduced) 0f else 1f, scale(plan.catchMs + 800))
            assertEquals(0f, scale(plan.timing.durationMs - 100))
        }
    }
}
