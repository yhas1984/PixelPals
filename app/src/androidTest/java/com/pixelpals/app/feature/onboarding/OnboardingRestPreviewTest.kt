package com.pixelpals.app.feature.onboarding

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.HomeSceneView
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders the official BABY REST preview used by the onboarding carousel for every
 * base companion, in normal and reduced-motion modes, and saves review PNGs.
 * Uses a detached HomeSceneView in its preview mode; no user data or prefs are
 * changed.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingRestPreviewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun everyBaseCompanionRendersItsOfficialRestPreview(): Unit = runBlocking {
        val output = File(context.cacheDir, "onboarding-rest-review").apply { mkdirs() }
        for (pet in OnboardingCarouselPolicy.pages) {
            val scene = prepareScene()
            withContext(Dispatchers.Main.immediate) { scene.loadPet(pet, PetStage.BABY) }
            val pixels = renderAndCount(scene, output, pet.name.lowercase() + "-baby-rest")
            assertTrue("$pet must be in the official REST state", scene.isRestingPreview)
            assertTrue("$pet rest preview rendered an empty frame ($pixels px)", pixels > 1_000)
        }
    }

    @Test
    fun reducedMotionKeepsTheOfficialRestPose(): Unit = runBlocking {
        val output = File(context.cacheDir, "onboarding-rest-review").apply { mkdirs() }
        for (pet in OnboardingCarouselPolicy.pages) {
            val scene = prepareScene(reducedMotion = true)
            withContext(Dispatchers.Main.immediate) { scene.loadPet(pet, PetStage.BABY) }
            val pixels = renderAndCount(scene, output, pet.name.lowercase() + "-baby-rest-reduced")
            assertTrue("$pet reduced-motion rest preview must stay in REST", scene.isRestingPreview)
            assertTrue("$pet reduced-motion rest preview rendered an empty frame ($pixels px)", pixels > 1_000)
        }
    }

    private fun prepareScene(reducedMotion: Boolean = false): HomeSceneView {
        var scene: HomeSceneView? = null
        instrumentation.runOnMainSync {
            scene = HomeSceneView(context).apply {
                enterRestPreview()
                previewReducedMotion = reducedMotion
            }
        }
        return requireNotNull(scene)
    }

    /**
     * Renders after ~3.2 s of rest time (4 s of real time at the 0.8x preview)
     * so entry transitions and the dream bubble are visible.
     */
    private fun renderAndCount(scene: HomeSceneView, output: File, name: String): Int {
        var pixels: Int = 0
        instrumentation.runOnMainSync {
            scene.measure(
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
            )
            scene.layout(0, 0, 540, 540)
            repeat(120) { scene.advanceScene(33L) }
            val bitmap = Bitmap.createBitmap(540, 540, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.TRANSPARENT)
                scene.draw(Canvas(bitmap))
                val pixelsArray = IntArray(540 * 540)
                bitmap.getPixels(pixelsArray, 0, 540, 0, 0, 540, 540)
                pixels = pixelsArray.count { (it ushr 24) > 16 }
                output.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bitmap.recycle()
            }
        }
        return pixels
    }
}
