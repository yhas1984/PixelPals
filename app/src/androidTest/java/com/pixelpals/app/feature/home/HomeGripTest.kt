package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

class HomeGripTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private class Touch(val scene: HomeSceneView) {
        private var down: Long = SystemClock.uptimeMillis()
        private var clock: Long = down
        var clicks: Int = 0
        var objects: Int = 0
        val actor = HomeSceneView::class.java.getDeclaredField("actor")
            .apply { isAccessible = true }.get(scene) as RectF

        init {
            scene.onPet = { clicks++ }
            scene.onObject = { objects++ }
        }

        fun send(action: Int, x: Float, y: Float, delay: Long = 30) {
            clock += delay
            if (action == MotionEvent.ACTION_DOWN) down = clock
            val e = MotionEvent.obtain(down, clock, action, x, y, 0)
            try { scene.dispatchTouchEvent(e) } finally { e.recycle() }
        }

        fun hold() {
            send(MotionEvent.ACTION_DOWN, actor.centerX(), actor.centerY())
            send(MotionEvent.ACTION_MOVE, actor.centerX(), actor.centerY(),
                ViewConfiguration.getLongPressTimeout().toLong() + 1)
        }

        fun tap(x: Float, y: Float) {
            send(MotionEvent.ACTION_DOWN, x, y)
            send(MotionEvent.ACTION_UP, x, y)
        }
    }

    private fun forAges(pet: PetType, test: Touch.() -> Unit) = runBlocking {
        withContext(Dispatchers.Main) {
            for (stage in PetStage.entries) {
                val isolated = IsolatedHomeContext(context)
                // The review hour controls room lighting. Grip also checks the device's real bedtime.
                CompanionPreferences(isolated).apply {
                    restSchedule = restSchedule.copy(enabled = false, followDoNotDisturb = false)
                }
                val scene = HomeSceneView(isolated).apply {
                    layout(0, 0, 1000, 760)
                    reviewSeed = 376
                    reviewHour = 14
                }
                val image = Bitmap.createBitmap(1000, 760, Bitmap.Config.ARGB_8888)
                try {
                    if (pet == PetType.TELA)
                        scene.placements = listOf(HomeDecorationEntity("tela", "oak_shelf", 2, 0))
                    scene.loadPet(pet, stage)
                    scene.draw(Canvas(image))
                    Touch(scene).test()
                } finally {
                    scene.releasePet()
                    image.recycle()
                    isolated.clearPreferences()
                }
            }
        }
    }

    @Test fun telaAboveTheShelfAndTheFreeCornerHaveDifferentTargets() = forAges(PetType.TELA) {
        val overlap = RectF(415f, 330f, 560f, 475f)
        assertTrue(overlap.intersect(actor))
        tap(overlap.centerX(), overlap.centerY())
        assertEquals(1, clicks)
        assertEquals(0, objects)
        assertFalse(actor.contains(550f, 469f))
        tap(550f, 469f)
        assertEquals(1, clicks)
        assertEquals(1, objects)
    }

    @Test fun corgiLiftCannotOpenCareAndCancellationRestoresControl() = forAges(PetType.CORGI) {
        hold()
        assertTrue(scene.pickup?.held == true)
        send(MotionEvent.ACTION_MOVE, 390f, 215f)
        send(MotionEvent.ACTION_UP, 390f, 215f)
        assertTrue(scene.pickup?.held == false)
        repeat(24) { scene.advanceScene(50) }
        assertNull(scene.pickup)
        assertEquals(0, clicks)
        hold()
        assertNotNull(scene.pickup)
        send(MotionEvent.ACTION_CANCEL, 420f, 390f)
        assertNull(scene.pickup)
        tap(actor.centerX(), actor.centerY())
        assertEquals(1, clicks)
    }

    @Test fun movingEarlyBlocksLiftAndLeavingTheRoomCancelsAHold() = forAges(PetType.CORGI) {
        val x = actor.centerX()
        val y = actor.centerY()
        send(MotionEvent.ACTION_DOWN, x, y)
        send(MotionEvent.ACTION_MOVE, x + 36f, y)
        send(MotionEvent.ACTION_MOVE, x - 36f, y, 950)
        send(MotionEvent.ACTION_UP, x - 36f, y)
        assertNull(scene.pickup)
        assertEquals(0, clicks)
        hold()
        assertNotNull(scene.pickup)
        scene.isTravelling = true
        assertNull(scene.pickup)
        send(MotionEvent.ACTION_UP, x, y)
        assertEquals(0, clicks)
    }
}
