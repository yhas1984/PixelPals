package com.pixelpals.app.feature.care

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneController
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.home.HomeRestArtwork
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.CorgiBehavior
import com.pixelpals.app.feature.overlay.behavior.PetAtlasSpec
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Corgi baby pack smoke: same six care actions and home loaders, separate baby assets. */
@RunWith(AndroidJUnit4::class)
class CorgiBabyPackTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val assets = context.assets

    @Test fun babyCarePackLoadsAndRendersEveryAction(): Unit = runBlocking {
        assertTrue(CarePoseLoader.isAvailable(assets, PetType.CORGI, PetStage.BABY))
        assertTrue("adult pack must stay untouched", CarePoseLoader.isAvailable(assets, PetType.CORGI, PetStage.ADULT))
        val pack: CarePosePack = CarePoseLoader.load(assets, PetType.CORGI, PetStage.BABY)
        assertEquals(24, pack.spec.atlas.frameCount)
        assertEquals(6, pack.spec.timings.size)
        assertEquals("pets/corgi/baby/care_v1.png", pack.spec.atlas.atlasPath)
        assertEquals(24, pack.spec.anchors.size)
        assertTrue(pack.bitmap.hasAlpha())

        val output: Bitmap = Bitmap.createBitmap(640, 440, Bitmap.Config.ARGB_8888)
        val renderer: CareSceneRenderer = CareSceneRenderer()
        for (action: CareSceneAction in CareSceneAction.entries) {
            val scene: CareSceneController = CareSceneController(
                action,
                CareSceneMode.AUTOMATIC,
                pack.spec.timings.getValue(action),
            )
            var completions: Int = 0
            repeat(80) { step ->
                if (step % 5 == 0) {
                    output.eraseColor(Color.TRANSPARENT)
                    renderer.draw(Canvas(output), pack, scene, reducedMotion = false, gentle = false)
                    if (step == 0) {
                        val pixels: IntArray = IntArray(output.width * output.height)
                        output.getPixels(pixels, 0, output.width, 0, 0, output.width, output.height)
                        assertTrue("baby $action has visible art", pixels.count { Color.alpha(it) > 128 } > 2_000)
                    }
                }
                if (scene.advance(100L)) completions++
            }
            assertEquals("baby $action completes once", 1, completions)
            assertTrue(scene.isComplete)
        }
        output.recycle()
        pack.bitmap.recycle()
    }

    @Test fun babyHomeArtworkAndIconAreLoadable(): Unit = runBlocking {
        assertEquals("pets/corgi/baby", PetStageVisuals.assetFolder(PetType.CORGI, PetStage.BABY))
        assertEquals(R.drawable.pet_corgi_baby, PetStageVisuals.iconRes(PetType.CORGI, PetStage.BABY))
        assertNotNull(HomeLocomotion.load(context, PetType.CORGI, PetStage.BABY))
        assertNotNull(HomeRestArtwork.load(context, PetType.CORGI, PetStage.BABY))
        assertNotNull(HomeLocomotion.load(context, PetType.CORGI, PetStage.ADULT))
    }

    @Test fun babyOverlayBehaviorLoadsBabyAtlasAndDrawsAllFrames(): Unit = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var bridge: TestPetBridge
        lateinit var behavior: CorgiBehavior
        instrumentation.runOnMainSync {
            bridge = TestPetBridge(
                context = context,
                petType = PetType.CORGI,
                petSpriteSize = 160,
                overlayPetType = PetType.CORGI,
                petStage = PetStage.BABY,
            )
            behavior = CorgiBehavior(bridge, SeededPetRandom(8))
        }
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            repeat(100) { if (loading.getBoolean(behavior)) delay(50) }
            instrumentation.runOnMainSync {
                assertFalse("baby overlay atlas loads", loading.getBoolean(behavior))
                val spec = BaseBehavior::class.java.getDeclaredField("spriteSheetSpec").apply { isAccessible = true }
                    .get(behavior) as PetAtlasSpec
                assertEquals("pets/corgi/baby/corgi_motion_v2.png", spec.atlasPath)
                assertEquals(23, spec.frameCount)
                val rects = BaseBehavior::class.java.getDeclaredField("spriteFrameRects").apply { isAccessible = true }
                    .get(behavior) as List<*>
                assertEquals(23, rects.size)

                val tile = Bitmap.createBitmap(320, 320, Bitmap.Config.ARGB_8888)
                val sheet = Bitmap.createBitmap(320 * 7, 320 * 4, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(sheet)
                canvas.drawColor(Color.rgb(244, 236, 224))
                val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 18f }
                try {
                    for (index in 0..22) {
                        tile.eraseColor(Color.TRANSPARENT)
                        bridge.currentFrame = index
                        behavior.onDraw(Canvas(tile), 160f, 160f)
                        val x = (index % 7) * 320f
                        val y = (index / 7) * 320f
                        canvas.drawBitmap(tile, x, y, null)
                        canvas.drawText("$index", x + 8f, y + 24f, label)
                        if (index in setOf(0, 2, 3, 4, 5, 8, 10, 17, 20)) {
                            val pixels = IntArray(tile.width * tile.height)
                            tile.getPixels(pixels, 0, tile.width, 0, 0, tile.width, tile.height)
                            assertTrue("overlay frame $index has visible art", pixels.count { Color.alpha(it) > 128 } > 1_500)
                        }
                    }
                    val dir = (context.getExternalFilesDir("corgi-baby-review") ?: context.cacheDir).apply { mkdirs() }
                    File(dir, "overlay-frames.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } finally {
                    sheet.recycle()
                    tile.recycle()
                }

                // Resting must use the reviewed sit transition frames from the baby atlas.
                bridge.currentFrame = 0
                behavior.resumeAfterCare(false, true)
                repeat(40) { behavior.updateIdle(1f / 60f) }
                assertTrue("rest uses baby sit transition frames: ${bridge.currentFrame}", bridge.currentFrame in 15..19)
            }
        } finally {
            instrumentation.runOnMainSync { behavior.destroy() }
        }
    }
}
