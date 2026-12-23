package com.pixelpals.app

import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.core.view.doOnAttach
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pixelpals.app.core.domain.PetType
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PetWindowFrameTest {
    private val launch = PetView::class.java.getDeclaredMethod("launchPhysics",
        Float::class.javaPrimitiveType, Float::class.javaPrimitiveType).apply { isAccessible = true }
    private val frame = PetView::class.java.getDeclaredMethod("advanceFrame",
        Int::class.javaPrimitiveType, Float::class.javaPrimitiveType).apply { isAccessible = true }

    /** Exercise Android's real window manager without requiring system overlay permission. */
    @Test fun oneWindowMovePerDrawKeepsTheFinalPositionAndCloudAnchor() {
        ActivityScenario.launch(CompanionSettingsActivity::class.java).use { scenario ->
            for (pet in listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)) {
                lateinit var view: PetView
                val attached = CountDownLatch(1)
                val moves = mutableListOf<Pair<Int, Int>>()
                scenario.onActivity { activity ->
                    view = PetView(activity, 1080, 2400, 240, pet)
                    val params = WindowManager.LayoutParams(300, 300,
                        WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                        PixelFormat.TRANSLUCENT).apply {
                        gravity = Gravity.TOP or Gravity.START
                        token = activity.window.decorView.windowToken
                        x = 170
                        y = 470
                    }
                    view.doOnAttach { attached.countDown() }
                    activity.windowManager.addView(view, params)
                }
                val ready = attached.await(5, TimeUnit.SECONDS)
                scenario.onActivity { activity ->
                    try {
                        assertTrue(ready)
                        assertEquals(300, view.width)
                        view.onDesktopPositionChanged = { x, y -> moves.add(x to y) }
                        fun reset() {
                            val position = requireNotNull(view.getWindowParams())
                            position.x = 200
                            position.y = 500
                            view.updateWindowLayout(position)
                            moves.clear()
                            launch.invoke(view, 650f, 340f)
                        }
                        reset()
                        repeat(4) { frame.invoke(view, 1, 1f / 60f) }
                        assertEquals(4, moves.size)
                        val expected = moves.last()
                        reset()
                        frame.invoke(view, 4, 1f / 60f)
                        assertEquals(listOf(expected), moves)
                        assertEquals(view.windowX + 120 to view.windowY, expected)
                        val physical = view.layoutParams as WindowManager.LayoutParams
                        assertEquals(view.windowX - 30, physical.x)
                        assertEquals(view.windowY - 30, physical.y)
                        assertEquals(activity.window.decorView.windowToken, physical.token)
                        assertTrue(physical.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
                        val direct = requireNotNull(view.getWindowParams())
                        direct.x += 10
                        view.updateWindowLayout(direct)
                        view.updateWindowLayout(direct)
                        assertEquals(2, moves.size)
                        assertEquals(direct.x + 120 to direct.y, moves.last())
                    } finally {
                        activity.windowManager.removeViewImmediate(view)
                    }
                    val detached = requireNotNull(view.getWindowParams())
                    detached.x += 15
                    view.updateWindowLayout(detached)
                    assertEquals(detached.x, view.getWindowParams()?.x)
                    assertEquals(2, moves.size)
                }
            }
        }
    }
}
