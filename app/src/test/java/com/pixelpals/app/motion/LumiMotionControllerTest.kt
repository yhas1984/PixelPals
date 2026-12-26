package com.pixelpals.app.core.motion

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.LumiOrb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LumiMotionControllerTest {
    @Test
    fun waitingForTheUserFinishesTheStarAndStillAllowsSleep() {
        val controller = controller()
        assertTrue(controller.startMagicFlourish())
        repeat(540) {
            controller.update(1f / 60f, shouldSleep = false, waitForGame = true)
            assertTrue(controller.mode == LumiMode.MAGIC || controller.mode == LumiMode.IDLE)
        }
        assertEquals(LumiMode.IDLE, controller.mode)
        controller.update(1f / 60f, shouldSleep = true, waitForGame = true)
        assertEquals(LumiMode.SLEEP, controller.mode)
    }

    @Test
    fun interactionsAlternateBetweenSocialAndMagic() {
        val controller = controller()

        assertEquals("front_social", controller.startInteraction())
        controller.update(1f, shouldSleep = false)
        assertEquals("magic", controller.startInteraction())
    }

    @Test
    fun magicFlourishRunsOnceFromIdleAndReturnsToIdle() {
        val controller = controller()
        assertTrue(controller.startMagicFlourish())
        assertEquals(LumiMode.MAGIC, controller.mode)
        assertTrue("No debe encadenar otra magia mientras se está ejecutando", !controller.startMagicFlourish())
        advance(controller, .5f, 60)
        assertEquals(LumiMode.IDLE, controller.mode)
    }

    @Test
    fun autonomousMovementStaysInsideViewport() {
        val controller = controller()
        controller.setPosition(120f, 700f)

        repeat(600) {
            controller.update(1f / 60f, shouldSleep = false)
            val pose = controller.getPose()
            assertTrue(pose.x in 40f..1_040f)
            assertTrue(pose.y in 40f..2_360f)
            assertTrue(pose.frameIndex in 0..39)
        }
    }

    @Test
    fun longSleepHoldsLastCurlFrameWithoutLooping() {
        val controller = controller()
        advance(controller, 1.25f, 60)
        advance(controller, 8f, 60)
        assertEquals(LumiMode.SLEEP, controller.mode)
        assertEquals(35, controller.getPose().frameIndex)
    }

    @Test
    fun wakeReversesFromPartialSleepPoseAndRunsQueuedTap() {
        val controller = controller()
        advance(controller, 1.25f, 60)
        advance(controller, 0.25f, 60)
        assertEquals("front_social", controller.startInteraction())
        assertEquals(LumiMode.WAKE, controller.mode)
        assertEquals(33, controller.getPose().frameIndex)
        advance(controller, 0.2f, 60)
        assertEquals(32, controller.getPose().frameIndex)
        assertEquals("front_social", controller.startInteraction())
        advance(controller, 0.2f, 60)
        assertEquals(LumiMode.SOCIAL, controller.mode)
        assertEquals(24, controller.getPose().frameIndex)
        assertEquals("magic", controller.startInteraction())
    }

    @Test
    fun fullCurlWakeTakesFourFramesAndKeepsPosition() {
        val controller = controller()
        advance(controller, 1.25f, 60)
        advance(controller, 6.4f, 60)
        controller.setPosition(321f, 654f)
        val before = controller.getPose()
        assertEquals(35, before.frameIndex)
        controller.startInteraction()
        advance(controller, 0.2f, 60)
        assertEquals(34, controller.getPose().frameIndex)
        advance(controller, 0.2f, 60)
        assertEquals(33, controller.getPose().frameIndex)
        advance(controller, 0.2f, 60)
        assertEquals(32, controller.getPose().frameIndex)
        advance(controller, 0.2f, 60)
        val after = controller.getPose()
        assertEquals(LumiMode.SOCIAL, after.mode)
        assertEquals(before.x, after.x, 0f)
        assertEquals(before.y, after.y, 0f)
        assertEquals(before.facingRight, after.facingRight)
    }

    @Test
    fun wakeCompletesAtThirtySixtyAndOneTwentyHertz() {
        listOf(30, 60, 120).forEach { rate ->
            val controller = controller()
            controller.setPosition(321f, 654f)
            advance(controller, 1.25f, rate)
            advance(controller, 6.4f, rate)
            val before = controller.getPose()
            controller.startInteraction()
            advance(controller, 0.8f, rate)
            val after = controller.getPose()
            assertEquals("rate=$rate", LumiMode.SOCIAL, after.mode)
            assertEquals("rate=$rate", before.x, after.x, 0f)
            assertEquals("rate=$rate", before.y, after.y, 0f)
        }
    }

    @Test
    fun clearingSleepConditionReversesBeforeIdle() {
        val controller = controller()
        advance(controller, 8f, 60)
        val sleeping = controller.getPose()
        val waking = controller.update(1f / 60f, shouldSleep = false)
        assertEquals(LumiMode.WAKE, waking.mode)
        assertEquals(sleeping.frameIndex, waking.frameIndex)
        advance(controller, .8f, 60)
        assertEquals(LumiMode.IDLE, controller.mode)
        assertEquals(sleeping.x, controller.getPose().x, 0f)
        assertEquals(sleeping.y, controller.getPose().y, 0f)
    }

    @Test
    fun resetClearsQueuedSleepInteraction() {
        val controller = controller()
        advance(controller, 1.25f, 60)
        assertEquals("front_social", controller.startInteraction())
        controller.reset()
        assertEquals(LumiMode.IDLE, controller.mode)
        assertEquals("magic", controller.startInteraction())
        assertEquals(LumiMode.MAGIC, controller.mode)
    }

    private fun advance(controller: LumiMotionController, seconds: Float, rate: Int): Unit {
        val steps: Int = kotlin.math.ceil(seconds * rate).toInt()
        val delta: Float = 1f / rate
        repeat(steps) { controller.update(delta, shouldSleep = controller.mode != LumiMode.WAKE) }
    }

    @Test fun idleAndWalkKeepTheOrbOnTheSameSideUntilTheTurnCommits() {
        for (stage in PetStage.entries) {
            for (frame in 0..15) {
                val onLeft = (LumiOrb.at(stage, frame).u < .5f) xor LumiOrb.mirrored(frame)
                assertEquals("$stage frame $frame", frame < 14, onLeft)
            }
        }
    }

    @Test fun walkMatchesDisplacementAndStopsExactlyAtTheRequestedSpot() {
        for (rate in listOf(30, 60, 120)) for (scale in listOf(.76f, 1f)) {
            val actor = controller(scale)
            actor.setPosition(300f, 500f)
            actor.visitSpot(.5f)
            var travelled = 0f
            var maxStep = 0f
            var lastStep = 0f
            for (tick in 1..rate * 4) {
                val pose = actor.update(1f / rate, false)
                lastStep = pose.x - 300f - travelled
                travelled = pose.x - 300f
                maxStep = maxOf(maxStep, lastStep)
                if (pose.mode != LumiMode.WALK) break
                assertEquals(2 + (travelled / (56f * scale) * 2f).toInt() % 2, pose.frameIndex)
            }
            assertEquals(240f, travelled, .01f)
            assertTrue(lastStep < maxStep * .4f)
            assertEquals(LumiMode.IDLE, actor.mode)
        }
    }

    @Test fun astralSleepReversesOnlyThePosesReachedAtEveryRefreshRate() {
        val frames = listOf(32, 40, 33, 41, 34)
        for (rate in listOf(30, 60, 120)) for ((last, seconds) in listOf(.6f, 1.48f, 2f, 3.08f, 4f).withIndex()) {
            val actor = controller(astral = true)
            actor.holdIdle(0f)
            actor.update(0f, true)
            val reached = mutableListOf<Int>()
            repeat((seconds * rate).toInt()) {
                val frame = actor.update(1f / rate, true).frameIndex
                if (reached.lastOrNull() != frame) reached.add(frame)
            }
            assertEquals(frames.take(last + 1), reached)
            val wake = mutableListOf<Int>()
            repeat(rate * 2) {
                val pose = actor.update(1f / rate, false)
                if (pose.mode == LumiMode.WAKE && wake.lastOrNull() != pose.frameIndex) wake.add(pose.frameIndex)
            }
            assertEquals(reached.reversed(), wake)
        }
    }

    private fun controller(scale: Float = 1f, astral: Boolean = false): LumiMotionController {
        val controller = LumiMotionController(FixedRandom(0.7f), scale)
        controller.setSpec(
            LumiMotionSpec(
                clips = listOf(
                    LumiMotionClip("idle", listOf(0, 1), loop = true, frameDurationSeconds = 0.2f),
                    LumiMotionClip("walk", listOf(2, 3), loop = true, frameDurationSeconds = 0.1f),
                    LumiMotionClip("turn", listOf(4, 5), loop = false, frameDurationSeconds = 0.1f),
                    LumiMotionClip("hop_up", listOf(6), loop = false, frameDurationSeconds = 0.1f),
                    LumiMotionClip("hop_down", listOf(7), loop = false, frameDurationSeconds = 0.1f),
                    LumiMotionClip("pounce", listOf(8), loop = false, frameDurationSeconds = 0.1f),
                    LumiMotionClip("front_social", listOf(24, 25, 26, 27), loop = false, frameDurationSeconds = 0.1f),
                    if (astral) LumiMotionClip("sleep", listOf(32, 40, 33, 41, 34), false, 1.28f, astralRest = true)
                    else LumiMotionClip("sleep", listOf(32, 33, 34, 35), loop = false, frameDurationSeconds = 0.2f),
                    LumiMotionClip("magic", listOf(36, 37, 38, 39), loop = false, frameDurationSeconds = 0.1f),
                ).associateBy { it.id },
            )
        )
        controller.updateViewport(1_080, 2_400, 80f, 0, 0)
        return controller
    }

    private class FixedRandom(private val value: Float) : PetRandom {
        override fun nextFloat(): Float = value

        override fun nextInt(from: Int, until: Int): Int = from
    }
}
