package com.pixelpals.app.core.runtime.pets

import com.pixelpals.app.core.motion.PetAnimationClip
import com.pixelpals.app.core.motion.PetBounds
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.runtime.PetEnvironment
import com.pixelpals.app.core.runtime.PetEvent
import com.pixelpals.app.core.runtime.PetInteractionState
import com.pixelpals.app.core.runtime.PetRuntime
import com.pixelpals.app.core.runtime.PetRuntimeStatus
import com.pixelpals.app.core.runtime.PetSurface
import com.pixelpals.app.core.runtime.PetVector
import com.pixelpals.app.status.PetMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YukiRuntimeBrainTest {
    private val bounds = PetBounds.compute(1_080, 2_400, 160, 100, 200)
    @Test fun affectionPreservesHotAndPartiallyReformingBodies(): Unit {
        val runtime = runtime(YukiSequenceRandom(), temperatureCelsius = 24f)
        runtime.dispatch(PetEvent.EnvironmentChanged(environment(42f)))
        runtime.dispatch(PetEvent.Tick(.96f))
        for (cooling: Boolean in listOf(false, true)) {
            if (cooling) {
                runtime.dispatch(PetEvent.EnvironmentChanged(environment(34f)))
                runtime.dispatch(PetEvent.Tick(.32f))
            }
            val before = runtime.dispatch(PetEvent.Tick(0f))
            val elapsed: Float = runtime.snapshot().brainState.elapsedSeconds
            for (event: PetEvent in listOf(PetEvent.Tap, PetEvent.HoldStarted, PetEvent.HoldReleased)) {
                val after = runtime.dispatch(event)
                assertEquals("melt", after.clipId)
                assertEquals(before.frame, after.frame)
                assertEquals(before.transform, after.transform)
                assertEquals(elapsed, runtime.snapshot().brainState.elapsedSeconds, .001f)
            }
        }
        assertEquals("idle", runtime.dispatch(PetEvent.Tick(.96f)).clipId)
        assertEquals("happy", runtime.dispatch(PetEvent.Tap).clipId)
    }
    @Test fun restoredSharedHeatKeepsIntermediateTemperatureMelted(): Unit {
        val runtime = runtime(YukiSequenceRandom(), temperatureCelsius = 36f)
        assertEquals("melt", runtime.dispatch(PetEvent.EnvironmentChanged(
            environment(36f).copy(yukiHeatLatched = true))).clipId)
        runtime.dispatch(PetEvent.Tick(.96f))
        runtime.dispatch(PetEvent.EnvironmentChanged(environment(34f).copy(yukiHeatLatched = false)))
        assertEquals("idle", runtime.dispatch(PetEvent.Tick(.96f)).clipId)
        assertEquals("idle", runtime.dispatch(PetEvent.EnvironmentChanged(
            environment(36f).copy(yukiHeatLatched = false))).clipId)
    }

    @Test
    fun temperatureUsesHysteresisBeforeLeavingMelt() {
        val runtime = runtime(YukiSequenceRandom(), temperatureCelsius = 24f)

        assertEquals("melt", runtime.dispatch(PetEvent.EnvironmentChanged(environment(38f))).clipId)
        assertEquals("melt", runtime.dispatch(PetEvent.EnvironmentChanged(environment(36f))).clipId)
        assertEquals("idle", runtime.dispatch(PetEvent.EnvironmentChanged(environment(35f))).clipId)
    }

    @Test
    fun thermalUpdatesDoNotRestartMeltingOrFlashAnUnmeltedBody() {
        val runtime = runtime(YukiSequenceRandom(), temperatureCelsius = 24f)
        val entry = runtime.dispatch(PetEvent.EnvironmentChanged(environment(38f)))
        assertEquals(1f, entry.transform.scaleY, .001f)
        val halfway = runtime.dispatch(PetEvent.Tick(.48f))
        assertTrue(halfway.transform.scaleY in .84f.. .99f)
        val refreshed = runtime.dispatch(PetEvent.EnvironmentChanged(environment(39f)))
        assertEquals(halfway.transform.scaleY, refreshed.transform.scaleY, .001f)
        assertEquals(.48f, runtime.snapshot().brainState.elapsedSeconds, .001f)
        val melted = runtime.dispatch(PetEvent.Tick(.5f))
        assertEquals(.84f, melted.transform.scaleY, .001f)
        assertEquals(melted.transform.scaleY, runtime.dispatch(PetEvent.Paused).transform.scaleY, .001f)
        assertEquals(melted.transform.scaleY, runtime.dispatch(PetEvent.Resumed).transform.scaleY, .001f)
        val cooling = runtime.dispatch(PetEvent.EnvironmentChanged(environment(34f)))
        assertEquals(melted.transform.scaleY, cooling.transform.scaleY, .001f)
        val reforming = runtime.dispatch(PetEvent.Tick(.48f))
        assertTrue(reforming.transform.scaleY > cooling.transform.scaleY)
        assertTrue(reforming.frame < cooling.frame)
        assertEquals(reforming.transform.scaleY, runtime.dispatch(PetEvent.Paused).transform.scaleY, .001f)
        assertEquals(reforming.transform.scaleY, runtime.dispatch(PetEvent.Resumed).transform.scaleY, .001f)
        val reheated = runtime.dispatch(PetEvent.EnvironmentChanged(environment(38f)))
        assertEquals(reforming.transform.scaleY, reheated.transform.scaleY, .001f)
        runtime.dispatch(PetEvent.EnvironmentChanged(environment(34f)))
        assertEquals("idle", runtime.dispatch(PetEvent.Tick(.5f)).clipId)
    }

    @Test
    fun tapRunsCuriosityAndReturnsToIdle() {
        val runtime = runtime(YukiSequenceRandom())

        val curiosity = runtime.dispatch(PetEvent.Tap)
        assertEquals("happy", curiosity.clipId)
        assertEquals(YukiRuntimeMode.CURIOSITY, runtime.snapshot().brainState.mode)

        assertEquals("idle", runtime.dispatch(PetEvent.Tick(1.7f)).clipId)
    }

    @Test
    fun walkStaysGroundedBoundedAndWithinDeclaredSpeed() {
        val runtime = runtime(YukiSequenceRandom(0.1f, 0.9f), initialX = 100f)
        assertEquals("walk", runtime.dispatch(PetEvent.Tick(3.1f)).clipId)

        var previousX = runtime.snapshot().position.x
        repeat(300) {
            val output = runtime.dispatch(PetEvent.Tick(1f / 60f))
            assertEquals(bounds.floor.toFloat(), output.position.y, 0.01f)
            assertTrue(output.position.x in bounds.left.toFloat()..bounds.right.toFloat())
            assertTrue(
                kotlin.math.abs(output.position.x - previousX) <=
                    YukiRuntimeDefinition.WALK_SPEED_PIXELS_PER_SECOND / 60f + 0.05f,
            )
            previousX = output.position.x
        }
    }

    @Test
    fun walkAcceleratesGentlyWithoutStretchingOrFloating() {
        val runtime = runtime(YukiSequenceRandom(0.1f, 0.9f), initialX = 100f)
        assertEquals("walk", runtime.dispatch(PetEvent.Tick(3.1f)).clipId)
        val startX = runtime.snapshot().position.x
        val first = runtime.dispatch(PetEvent.Tick(1f / 60f))
        assertTrue("Walk starts at full speed", first.position.x - startX < .05f)
        repeat(120) {
            val output = runtime.dispatch(PetEvent.Tick(1f / 60f))
            assertEquals(1f, output.transform.scaleY, .001f)
            assertEquals(0f, output.transform.offsetY, .001f)
        }
        assertTrue("Walk did not accelerate", runtime.snapshot().position.x > startX + 1f)
    }

    @Test
    fun flingUsesSoftGroundRecoveryAndExitsInteraction() {
        val runtime = runtime(YukiSequenceRandom())
        runtime.dispatch(
            PetEvent.DragStarted(
                pointer = PetVector(230f, bounds.floor + 30f),
                grabOffset = PetVector(30f, 30f),
            )
        )
        assertEquals("jump", runtime.dispatch(PetEvent.Flung(PetVector(-9_000f, -9_000f))).clipId)

        repeat(2_000) {
            if (runtime.snapshot().interaction != PetInteractionState.NONE) {
                runtime.dispatch(PetEvent.Tick(1f / 60f))
            }
        }

        assertEquals(PetInteractionState.NONE, runtime.snapshot().interaction)
        assertEquals("happy", runtime.snapshot().clipId)
        assertEquals(PetSurface.FLOOR, runtime.snapshot().surface)
        assertTrue(runtime.snapshot().position.x in bounds.left.toFloat()..bounds.right.toFloat())
        assertEquals(bounds.floor.toFloat(), runtime.snapshot().position.y, 0.5f)
        assertEquals("idle", runtime.dispatch(PetEvent.Tick(1.2f)).clipId)
    }

    @Test
    fun everyManifestClipIsReachable() {
        val reached = linkedSetOf("idle")
        reached += runtime(YukiSequenceRandom()).dispatch(PetEvent.Tap).clipId
        reached += runtime(YukiSequenceRandom()).dispatch(PetEvent.HoldStarted).clipId

        val flingRuntime = runtime(YukiSequenceRandom())
        flingRuntime.dispatch(
            PetEvent.DragStarted(
                pointer = PetVector(230f, bounds.floor + 30f),
                grabOffset = PetVector(30f, 30f),
            )
        )
        reached += flingRuntime.dispatch(PetEvent.Flung(PetVector(500f, -800f))).clipId
        reached += runtime(YukiSequenceRandom(), temperatureCelsius = 41f).snapshot().clipId
        reached += runtime(YukiSequenceRandom(0.1f, 0.9f)).dispatch(PetEvent.Tick(3.1f)).clipId
        reached += runtime(YukiSequenceRandom(0.75f)).dispatch(PetEvent.Tick(3.1f)).clipId
        reached += runtime(YukiSequenceRandom(0.95f, 0.5f)).dispatch(PetEvent.Tick(3.1f)).clipId

        assertEquals(YukiRuntimeDefinition.value.requiredClips, reached)
    }

    @Test fun measuredStrideHoldsTheFirstFootDuringAcceleration() {
        for (scale in listOf(.74f, 1f)) {
            val runtime = runtime(YukiSequenceRandom(.1f, .9f), initialX = 100f, gaitScale = scale)
            assertEquals("walk", runtime.dispatch(PetEvent.Tick(3.1f)).clipId)
            val poses = mutableSetOf<Int>()
            repeat(240) {
                val output = runtime.dispatch(PetEvent.Tick(1f / 60f))
                val steps = (output.position.x - 100f) / (70f * .22f * scale)
                assertEquals(steps.toInt() % 2, output.frame)
                poses += output.frame
            }
            assertEquals(setOf(0, 1), poses)
        }
    }

    private fun runtime(
        random: PetRandom,
        temperatureCelsius: Float = 24f,
        initialX: Float = 200f,
        gaitScale: Float = 1f,
    ): PetRuntime<YukiRuntimeState> = PetRuntime(
        definition = YukiRuntimeDefinition.value,
        gaitScale = gaitScale,
        brain = YukiRuntimeBrain(random),
        clips = clips(),
        initialStatus = PetRuntimeStatus(PetMood.HAPPY, 90, 80, 75, 85, 40),
        initialEnvironment = environment(temperatureCelsius),
        initialPosition = PetVector(initialX, bounds.floor.toFloat()),
    )

    private fun environment(temperatureCelsius: Float): PetEnvironment = PetEnvironment(
        bounds = bounds,
        batteryTemperatureCelsius = temperatureCelsius,
    )

    private fun clips(): List<PetAnimationClip> = listOf(
        clip("idle", 3, true, 0.38f),
        clip("blink", 1, false, 0.22f),
        clip("walk", 2, true, 0.22f),
        clip("jump", 2, false, 0.18f),
        clip("happy", 4, true, 0.23f),
        clip("melt", 3, false, 0.32f),
        clip("touch", 3, false, 0.30f),
        clip("sleep", 1, false, 0.50f),
    )

    private fun clip(id: String, count: Int, loop: Boolean, duration: Float): PetAnimationClip =
        PetAnimationClip(id, List(count) { it }, loop, duration)
}

private class YukiSequenceRandom(vararg values: Float) : PetRandom {
    private val remaining = values.toMutableList()

    override fun nextFloat(): Float = remaining.removeFirstOrNull() ?: 0f
    override fun nextInt(from: Int, until: Int): Int = from
}
