package com.pixelpals.app.feature.care

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.test.core.app.ActivityScenario
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.pixelpals.app.core.ads.AppOpenAdController
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.PetStatusEntity
import org.hamcrest.Matchers.allOf
import org.junit.Assert.*
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import com.pixelpals.app.data.prefs.SelectedPetStore
import kotlinx.coroutines.runBlocking

@RunWith(AndroidJUnit4::class)
class CareRestResultContinuityTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val coordinator = AppServices.careScenes(context)

    @Before fun requireDisposableEmulator(): Unit = assumeTrue(
        "Care panel test requires an emulator", Build.FINGERPRINT.contains("generic") || Build.MODEL.contains("Emulator") || Build.HARDWARE == "ranchu")

    @Test fun finishedManualStageDoesNotCaptureNewGestures(): Unit {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = CareStageView(context)
            val event = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 50f, 50f, 0)
            try {
                val scene = CareSceneController(CareSceneAction.REST, CareSceneMode.MANUAL, CareSceneTiming(100L, 50L))
                view.start(scene)
                assertTrue("active manual stage accepts gestures", view.onTouchEvent(event))
                scene.movePointer(CarePoint(.5f, .5f), CarePoint(.5f, .5f), true)
                scene.advance(100L)
                scene.advance(1L)
                assertTrue(scene.isComplete)
                assertFalse("completed stage must release gestures", view.onTouchEvent(event))
                val cancelled = CareSceneController(CareSceneAction.REST, CareSceneMode.MANUAL, CareSceneTiming(100L, 50L))
                view.start(cancelled)
                cancelled.cancel()
                assertFalse("cancelled stage must release gestures", view.onTouchEvent(event))
            } finally { event.recycle(); view.stop() }
        }
    }

    private fun tool(action: CareSceneAction) = onView(allOf(
        isAssignableFrom(Button::class.java),
        withText(context.getString(CareScenePanel.label(action))), isDisplayed()))

    private fun findPanel(view: View): CareScenePanel? {
        if (view is CareScenePanel) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findPanel(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun findStage(view: View): CareStageView? {
        if (view is CareStageView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findStage(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun CareStageView.readController(): CareSceneController? {
        val field = CareStageView::class.java.getDeclaredField("controller").apply { isAccessible = true }
        return field.get(this) as? CareSceneController
    }

    private fun CareStageView.captureFrame(): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    private fun await(timeoutMs: Long = 10_000L, predicate: () -> Boolean): Unit {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (!predicate() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(50L)
        assertTrue("condition was not reached", predicate())
    }
}
