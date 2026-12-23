package com.pixelpals.app.feature.overlay.behavior

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verifies Bloop performs the full three-act ghost routine with its real frames. */
@RunWith(AndroidJUnit4::class)
class BloopGhostActTest {
    @Test
    fun performsPeekPoofBooGiggleAndTenderSequence() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var bridge: TestPetBridge
        lateinit var behavior: BloopBehavior
        instrumentation.runOnMainSync {
            bridge = TestPetBridge(instrumentation.targetContext, PetType.BLOOP)
            behavior = BloopBehavior(bridge, SeededPetRandom(12))
        }
        try {
            val framesField = BaseBehavior::class.java.getDeclaredField("frames").apply { isAccessible = true }
            var loaded = false
            for (attempt in 0 until 80) {
                instrumentation.runOnMainSync {
                    val values = framesField.get(behavior) as List<*>
                    loaded = values.size == 8 && values.none { it == null }
                }
                if (loaded) break
                Thread.sleep(50)
            }
            assertTrue("Bloop frames must load before the ghost routine", loaded)

            val seen = mutableSetOf<Int>()
            instrumentation.runOnMainSync {
                val step = 1f / 30f
                repeat((22f / step).toInt()) {
                    behavior.updateIdle(step)
                    seen += bridge.currentFrame
                }
            }
            listOf(1, 2, 3, 5, 6).forEach { frame ->
                assertTrue("Bloop ghost routine never showed frame $frame; seen=$seen", frame in seen)
            }
        } finally {
            instrumentation.runOnMainSync { behavior.destroy() }
        }
    }
}
