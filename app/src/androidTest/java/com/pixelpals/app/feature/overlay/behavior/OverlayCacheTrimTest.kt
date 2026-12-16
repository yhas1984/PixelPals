package com.pixelpals.app.feature.overlay.behavior

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.DefaultPetRandom
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Hidden/background overlay trims unused frame/atlas/hit-mask caches. Active
 * behaviors keep their own bitmap references, so they must still draw safely
 * after the cache is evicted and until they are destroyed.
 */
@RunWith(AndroidJUnit4::class)
class OverlayCacheTrimTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun trimEvictsCachesAndTheActiveBehaviorStillDraws() {
        lateinit var bridge: TestPetBridge
        lateinit var behavior: PetBehavior
        instrumentation.runOnMainSync {
            bridge = TestPetBridge(context, PetType.CORGI)
            behavior = PetBehaviorFactory.create(PetType.CORGI, bridge, DefaultPetRandom(Random(31)))
        }
        waitForAssets(behavior)
        instrumentation.waitForIdleSync()
        assertTrue("Behavior should populate at least one bitmap cache", BaseBehavior.cachedEntryCount() > 0)

        val bitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        var afterTrim: Int = -1
        instrumentation.runOnMainSync {
            behavior.onDraw(canvas, 80f, 80f)
            BaseBehavior.trimMemoryCaches()
            afterTrim = BaseBehavior.cachedEntryCount()
            // The active behavior still owns its frames/atlas and must not crash
            // drawing a bitmap that is no longer in the shared cache.
            behavior.onDraw(canvas, 80f, 80f)
            behavior.destroy()
        }
        assertEquals("trimMemoryCaches must empty unused overlay caches", 0, afterTrim)
        bitmap.recycle()
    }

    private fun waitForAssets(behavior: PetBehavior) {
        repeat(30) {
            instrumentation.waitForIdleSync()
            if (hasLoadedAssets(behavior)) return
            Thread.sleep(100L)
        }
        assertTrue("Behavior did not load animation assets", hasLoadedAssets(behavior))
    }

    private fun hasLoadedAssets(behavior: PetBehavior): Boolean {
        val baseBehavior = behavior as BaseBehavior
        val framesField = BaseBehavior::class.java.getDeclaredField("frames").apply { isAccessible = true }
        val frames = framesField.get(baseBehavior) as List<*>
        val sheetField = BaseBehavior::class.java.getDeclaredField("spriteSheetBitmap").apply { isAccessible = true }
        val spriteSheet = sheetField.get(baseBehavior)
        return frames.any { it != null } || spriteSheet != null
    }
}
