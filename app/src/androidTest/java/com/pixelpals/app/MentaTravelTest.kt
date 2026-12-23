package com.pixelpals.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.feature.home.IsolatedHomeContext
import com.pixelpals.app.feature.home.awaitInstinctActor
import com.pixelpals.app.feature.home.releaseReplay
import com.pixelpals.app.feature.home.replayDesktop
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import com.pixelpals.app.feature.overlay.behavior.MentaBehavior
import com.pixelpals.app.feature.overlay.behavior.TestPetBridge
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MentaTravelTest {
    @Test fun longTripsCanPauseAndResumeWithoutAJump(): Unit = runBlocking {
        val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
        val image = Bitmap.createBitmap(360, 360, Bitmap.Config.ARGB_8888)
        try {
            withContext(Dispatchers.Main) {
                for (age in PetStage.entries) for (vertical in listOf(false, true)) {
                    val random = object : PetRandom by SeededPetRandom(7) {
                        override fun nextFloat(): Float = if (vertical) .8f else .5f
                    }
                    val view = context.replayDesktop(PetType.MENTA, age, random = random)
                    try {
                        view.layoutParams = WindowManager.LayoutParams().apply {
                            width = 360
                            height = 360
                            x = 340
                            y = 410
                        }
                        view.layout(0, 0, 360, 360)
                        view.draw(Canvas(image))
                        val actor = view.awaitInstinctActor() as MentaBehavior
                        actor.reset()
                        fun field(name: String) = MentaBehavior::class.java.getDeclaredField(name).apply { isAccessible = true }
                        val targetX = field("cruiseTargetX").getFloat(actor)
                        val targetY = field("cruiseTargetY").getFloat(actor)
                        val timer = field("modeTimer")
                        timer.setFloat(actor, field("modeDuration").getFloat(actor) / 2)
                        actor.updateIdle(.02f)
                        fun step() {
                            val x = view.windowX
                            val y = view.windowY
                            actor.updateIdle(.02f)
                            assertTrue(hypot((view.windowX - x).toFloat(), (view.windowY - y).toFloat()) <= 2f)
                        }
                        actor.onScheduledRestRequested(true)
                        repeat(45) { step() }
                        assertTrue(actor.canStartScheduledSleep(false))
                        assertTrue(actor.readyForInstinct)
                        val stopped = timer.getFloat(actor)
                        repeat(60) { step() }
                        assertEquals(stopped, timer.getFloat(actor), 0f)
                        actor.onScheduledRestRequested(false)
                        repeat(60) { step() }
                        assertTrue(timer.getFloat(actor) > stopped)
                        assertFalse(actor.readyForInstinct)
                        assertEquals(targetX, field("cruiseTargetX").getFloat(actor), 0f)
                        assertEquals(targetY, field("cruiseTargetY").getFloat(actor), 0f)
                    } finally { view.releaseReplay() }
                }
            }
        } finally {
            image.recycle()
            context.clearPreferences()
        }
    }

    @Test fun bedtimeKeepsTheDestinationButPreventsAnotherCrossing() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (age in PetStage.entries) for (vertical in listOf(false, true)) {
                val bridge = TestPetBridge(instrumentation.targetContext, PetType.MENTA,
                    overlayPetType = PetType.MENTA, petStage = age)
                // Both values would normally send Menta on another trip.
                val random = object : PetRandom by SeededPetRandom(7) {
                    override fun nextFloat(): Float = if (vertical) .8f else .5f
                }
                val actor = MentaBehavior(bridge, random)
                try {
                    actor.reset()
                    val type = MentaBehavior::class.java
                    fun field(name: String) = type.getDeclaredField(name).apply { isAccessible = true }
                    val endX = field("cruiseTargetX").getFloat(actor)
                    val endY = field("cruiseTargetY").getFloat(actor)
                    actor.onScheduledRestRequested(true)
                    assertFalse(actor.canStartScheduledSleep(false))
                    assertTrue(actor.canStartScheduledSleep(true))
                    field("modeTimer").setFloat(actor, field("modeDuration").getFloat(actor))
                    type.getDeclaredMethod(if (vertical) "updateClimb" else "updateSlither",
                        Float::class.javaPrimitiveType).apply { isAccessible = true }.invoke(actor, .016f)
                    assertEquals(endX, bridge.getWindowParams().x.toFloat(), .5f)
                    assertEquals(endY, bridge.getWindowParams().y.toFloat(), .5f)
                    assertTrue(actor.canStartScheduledSleep(false))
                    actor.onScheduledRestRequested(false)
                    actor.reset()
                    assertFalse(actor.canStartScheduledSleep(false))
                } finally { actor.destroy() }
            }
        }
    }

    @Test fun bothTravelModesFinishAtTheirDestinationWithStableBodyScale(): Unit {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            for (methodName: String in listOf("updateSlither", "updateClimb")) {
                val bridge = TestPetBridge(instrumentation.targetContext, PetType.MENTA)
                val behavior = MentaBehavior(bridge, SeededPetRandom(12))
                try {
                    fun set(name: String, value: Float): Unit {
                        MentaBehavior::class.java.getDeclaredField(name).apply { isAccessible = true }.setFloat(behavior, value)
                    }
                    set("startX", 300f); set("startY", 600f)
                    set("cruiseTargetX", 800f); set("cruiseTargetY", 1200f)
                    set("modeDuration", 10f)
                    val update = MentaBehavior::class.java.getDeclaredMethod(methodName,
                        Float::class.javaPrimitiveType).apply { isAccessible = true }
                    set("modeTimer", 5f)
                    update.invoke(behavior, .016f)
                    assertEquals(550, bridge.getWindowParams().x)
                    assertEquals(900, bridge.getWindowParams().y)
                    assertEquals(1f, bridge.animScaleY, 0f)
                    set("modeTimer", 10f)
                    update.invoke(behavior, .016f)
                    assertEquals(800, bridge.getWindowParams().x)
                    assertEquals(1200, bridge.getWindowParams().y)
                    assertEquals(0f, bridge.animOffsetX, 0f)
                    assertEquals(0f, bridge.animOffsetY, 0f)
                } finally { behavior.destroy() }
            }
        }
    }
}
