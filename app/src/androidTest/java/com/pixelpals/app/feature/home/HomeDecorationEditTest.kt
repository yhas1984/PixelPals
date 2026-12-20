package com.pixelpals.app.feature.home

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.database.HomeDecorationEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/** Tapping-based decoration editing: select an object, tap a free spot, or place from the tray. */
@RunWith(AndroidJUnit4::class)
class HomeDecorationEditTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private fun scene(): HomeSceneView {
        var created: HomeSceneView? = null
        instrumentation.runOnMainSync {
            created = HomeSceneView(context).apply {
                measure(
                    View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                layout(0, 0, measuredWidth, measuredHeight)
            }
        }
        return requireNotNull(created)
    }

    private fun slotCenter(column: Int, row: Int): Pair<Float, Float> =
        (137.5f + column * 175f) to (402.5f + row * 103f)

    private fun tap(view: HomeSceneView, x: Float, y: Float) {
        instrumentation.runOnMainSync {
            val now = SystemClock.uptimeMillis()
            val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
            val up = MotionEvent.obtain(now, now + 20, MotionEvent.ACTION_UP, x, y, 0)
            view.dispatchTouchEvent(down)
            view.dispatchTouchEvent(up)
            down.recycle(); up.recycle()
        }
    }

    @Test fun tappingPlacedObjectSelectsItAndFreeSpotMovesIt() {
        val view = scene()
        var selected: String? = "unset"
        val placed = mutableListOf<Triple<String, Int, Int>>()
        instrumentation.runOnMainSync {
            view.placements = listOf(HomeDecorationEntity("corgi", "ball", 0, 0))
            view.onEditSelectionChanged = { selected = it }
            view.onPlace = { id, column, row -> placed += Triple(id, column, row) }
            view.onObject = { fail("Edit-mode taps must not open the object dialog") }
            view.isEditing = true
        }
        val (objectX, objectY) = slotCenter(0, 0)
        tap(view, objectX, objectY)
        instrumentation.runOnMainSync { assertEquals("ball", selected) }
        assertTrue("selecting must not place anything", placed.isEmpty())

        val (targetX, targetY) = slotCenter(2, 1)
        tap(view, targetX, targetY)
        instrumentation.runOnMainSync {
            assertEquals(listOf(Triple("ball", 2, 1)), placed)
            assertNull(selected)
        }
    }

    @Test fun trayPlacementTapsIntoAFreeSpot() {
        val view = scene()
        var selected: String? = "unset"
        val placed = mutableListOf<Triple<String, Int, Int>>()
        instrumentation.runOnMainSync {
            view.placements = listOf(HomeDecorationEntity("corgi", "ball", 0, 0))
            view.onEditSelectionChanged = { selected = it }
            view.onPlace = { id, column, row -> placed += Triple(id, column, row) }
            view.beginPlacement("yarn")
        }
        instrumentation.runOnMainSync { assertEquals("yarn", selected) }
        val (x, y) = slotCenter(4, 2)
        tap(view, x, y)
        instrumentation.runOnMainSync {
            assertEquals(listOf(Triple("yarn", 4, 2)), placed)
            assertNull(selected)
        }
    }

    @Test fun clearSelectionAndExitingEditClearTheActiveObject() {
        val view = scene()
        var selected: String? = "unset"
        instrumentation.runOnMainSync {
            view.placements = listOf(HomeDecorationEntity("corgi", "ball", 0, 0))
            view.onEditSelectionChanged = { selected = it }
            view.isEditing = true
        }
        val (x, y) = slotCenter(0, 0)
        tap(view, x, y)
        instrumentation.runOnMainSync { assertEquals("ball", selected) }
        instrumentation.runOnMainSync { view.clearEditSelection() }
        instrumentation.runOnMainSync { assertNull(selected) }
        instrumentation.runOnMainSync { view.beginPlacement("yarn") }
        instrumentation.runOnMainSync { view.isEditing = false }
        instrumentation.runOnMainSync { assertNull(selected) }
    }

    @Test fun outsideEditModeTappingAnObjectStillOpensItsAction() {
        val view = scene()
        var opened: String? = null
        instrumentation.runOnMainSync {
            view.placements = listOf(HomeDecorationEntity("corgi", "ball", 0, 0))
            view.onObject = { opened = it.id }
            view.isEditing = false
        }
        val (x, y) = slotCenter(0, 0)
        tap(view, x, y)
        instrumentation.runOnMainSync { assertEquals("ball", opened) }
    }
}