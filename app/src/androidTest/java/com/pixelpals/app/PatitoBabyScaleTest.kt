package com.pixelpals.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.CompanionMotion
import com.pixelpals.app.feature.home.HomeLocomotion
import com.pixelpals.app.feature.overlay.behavior.BaseBehavior
import com.pixelpals.app.feature.overlay.behavior.DuckBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Regressions for Patito baby scale and size stability while moving. */
@RunWith(AndroidJUnit4::class)
class PatitoBabyScaleTest {
    @Test fun babyOverlayUsesBabyScaleAndNeverScalesTheBodyWhileWalking(): Unit {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var bridge: TestPetBridge
        lateinit var behavior: DuckBehavior
        instrumentation.runOnMainSync {
            bridge = TestPetBridge(
                instrumentation.targetContext, PetType.PATITO, 240,
                PetArtworkScale.forPet(PetType.PATITO, PetStage.BABY),
                overlayPetType = PetType.PATITO, petStage = PetStage.BABY,
            )
            val params = bridge.getWindowParams()!!
            params.y = bridge.groundY
            bridge.updateWindowLayout(params)
            behavior = DuckBehavior(bridge, deterministicRandom())
        }
        try {
            val loading = BaseBehavior::class.java.getDeclaredField("isLoading").apply { isAccessible = true }
            var ready = false
            for (attempt in 0 until 80) {
                instrumentation.runOnMainSync { ready = !loading.getBoolean(behavior) }
                if (ready) break
                Thread.sleep(25)
            }
            assertTrue("Patito baby atlas must load", ready)
            instrumentation.runOnMainSync {
                assertEquals(
                    "Overlay must use the baby-calibrated scale",
                    PetArtworkScale.forPet(PetType.PATITO, PetStage.BABY),
                    bridge.spriteScale, 0f,
                )
                val seen = linkedSetOf<Int>()
                var sawWalk = false
                var sawIdle = false
                repeat(8 * 60) {
                    behavior.updateIdle(1f / 60f)
                    seen += bridge.currentFrame
                    assertEquals("Horizontal flip must not stretch the body", 1f, abs(bridge.animScaleX), .001f)
                    assertEquals("Body height must stay constant while moving", 1f, bridge.animScaleY, .001f)
                    if (bridge.currentFrame in 10..15) sawWalk = true
                    if (bridge.currentFrame == 8) sawIdle = true
                }
                assertTrue("Samples must cover walking frames: $seen", sawWalk)
                assertTrue("Samples must cover idle/stop frame: $seen", sawIdle)
                assertTrue("Walking must use only the reviewed 6-pose walk bank: $seen", seen.all { it == 8 || it in 10..15 })
            }
        } finally {
            instrumentation.runOnMainSync { behavior.destroy() }
        }
    }

    @Test fun babyHomeIsVisiblySmallerThanAdult(): Unit {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val adultHeight = visibleHomeHeight(context, PetStage.ADULT)
        val babyHeight = visibleHomeHeight(context, PetStage.BABY)
        assertTrue("Adult Patito home artwork must render", adultHeight > 100)
        assertEquals("Patito growth should be visible in Home", adultHeight * .78, babyHeight.toDouble(), 2.0)
    }

    private fun visibleHomeHeight(context: android.content.Context, stage: PetStage): Int = runBlocking {
        val home = HomeLocomotion.load(context, PetType.PATITO, stage)
        val bitmap = Bitmap.createBitmap(340, 340, Bitmap.Config.ARGB_8888)
        try {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val side = 300f * PetArtworkScale.growthScale(PetType.PATITO, stage)
            home.draw(Canvas(bitmap), paint, RectF(170f - side / 2f, 320f - side, 170f + side / 2f, 320f),
                CompanionMotion(), false, "idle", 0f)
            var top = 340
            var bottom = -1
            for (y in 0 until 340) {
                for (x in 0 until 340) {
                    if (bitmap.getPixel(x, y) ushr 24 >= 16) {
                        if (y < top) top = y
                        if (y > bottom) bottom = y
                    }
                }
            }
            if (bottom >= top) bottom - top + 1 else 0
        } finally {
            bitmap.recycle()
        }
    }

    private fun deterministicRandom(): PetRandom = object : PetRandom {
        override fun nextFloat(): Float = .5f
        override fun nextInt(from: Int, until: Int): Int = from
    }
}
