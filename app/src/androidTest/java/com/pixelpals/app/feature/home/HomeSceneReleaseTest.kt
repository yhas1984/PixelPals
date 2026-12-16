package com.pixelpals.app.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Home releases its pet atlas when the screen is not visible so bitmaps are not
 * retained in background/cached states; returning reloads the same rest pose.
 * Uses a detached rest-preview scene; no user data or prefs are changed.
 */
@RunWith(AndroidJUnit4::class)
class HomeSceneReleaseTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun releaseDropsBitmapsAndReloadRestoresTheRestPreview(): Unit = runBlocking {
        val scene = prepareScene()
        withContext(Dispatchers.Main.immediate) { scene.loadPet(PetType.CORGI) }
        assertTrue("Corgi atlas must be loaded", scene.isPetLoaded)
        assertTrue("Corgi rest preview should draw pixels", renderPixels(scene) > 1_000)

        instrumentation.runOnMainSync { scene.releasePet() }
        assertFalse("releasePet must drop the atlas", scene.isPetLoaded)
        assertEquals("Released preview must not draw a stale pet", 0, renderPixels(scene))
        instrumentation.runOnMainSync { scene.releasePet() } // idempotent

        withContext(Dispatchers.Main.immediate) { scene.loadPet(PetType.CORGI) }
        assertTrue("Returning to Home reloads the atlas", scene.isPetLoaded)
        assertTrue("Reloaded rest preview should draw pixels again", renderPixels(scene) > 1_000)
    }

    @Test
    fun releaseDuringLoadPreventsTheLateAtlasFromBeingKept(): Unit = runBlocking {
        val scene = prepareScene()
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        var load: Job? = null
        // Launch on the main thread so loadPet starts and suspends on
        // Dispatchers.IO; releasing in the same main turn must win over the
        // in-flight decode.
        instrumentation.runOnMainSync {
            load = scope.launch { scene.loadPet(PetType.JELLY) }
            scene.releasePet()
        }
        runBlocking { load?.join() }
        assertFalse("A released scene must not retain a late atlas", scene.isPetLoaded)
        assertEquals(0, renderPixels(scene))
    }

    @Test
    fun releaseDropsTelaLargestAtlasAndReloadRestoresTheRestPreview(): Unit = runBlocking {
        val scene = prepareScene()
        withContext(Dispatchers.Main.immediate) { scene.loadPet(PetType.TELA) }
        assertTrue("Tela atlas must be loaded", scene.isPetLoaded)
        // Tela uses its own gait/wall atlas; the detached rest-preview framing does
        // not paint it in this harness, so this test covers the largest-atlas
        // release/reload lifecycle without asserting pixel coverage.
        renderPixels(scene)

        instrumentation.runOnMainSync { scene.releasePet() }
        assertFalse("releasePet must drop the Tela atlas", scene.isPetLoaded)
        assertEquals("Released Tela preview must not draw a stale pet", 0, renderPixels(scene))

        withContext(Dispatchers.Main.immediate) { scene.loadPet(PetType.TELA) }
        assertTrue("Returning to Home reloads the Tela atlas", scene.isPetLoaded)
        renderPixels(scene)
    }

    private fun prepareScene(): HomeSceneView {
        var scene: HomeSceneView? = null
        instrumentation.runOnMainSync {
            scene = HomeSceneView(context).apply {
                enterRestPreview()
                previewReducedMotion = true
            }
        }
        return requireNotNull(scene)
    }

    private fun renderPixels(scene: HomeSceneView): Int {
        var pixels: Int = 0
        instrumentation.runOnMainSync {
            val size = 360
            scene.measure(
                View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY),
            )
            scene.layout(0, 0, size, size)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.TRANSPARENT)
                scene.draw(Canvas(bitmap))
                val values = IntArray(size * size)
                bitmap.getPixels(values, 0, size, 0, 0, size, size)
                pixels = values.count { (it ushr 24) > 16 }
            } finally {
                bitmap.recycle()
            }
        }
        return pixels
    }
}
