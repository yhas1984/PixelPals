package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class CarryMotionTest {
    @Test fun alternatingTravelIsIndependentOfSamplingAndSize() {
        for (rate in listOf(20, 60, 120)) for (size in listOf(100f, 260f, 440f)) {
            fun waves(scale: Float, vertical: Boolean = false, period: Float = .28f): Int {
                val detector = HorizontalShake()
                detector.start(0f, 0f, 0L)
                return (1..rate * 2).count { i ->
                    val offset = sin(i * 6.283185f / rate / period) * scale * size
                    detector.move(if (vertical) offset * .1f else offset, if (vertical) offset else 0f, i * 1000L / rate, size)
                }
            }
            assertEquals(1, waves(.4f))
            assertEquals(0, waves(.1f))
            assertEquals(0, waves(.4f, vertical = true))
            assertEquals(0, waves(.4f, period = 1.2f))
        }
    }

    @Test fun shakingDoesNotConsumeALaterThrowOrNextGrab() {
        val hand = HorizontalShake()
        hand.start(0f, 0f, 0L)
        fun sweep(i: Int) = hand.move(if (i % 2 == 0) 0f else 60f, 0f, i * 120L, 120f)
        for (i in 1..3) assertFalse(sweep(i))
        assertTrue(sweep(4))
        assertTrue(hand.shouldDampen(500))
        for (i in 1..5) assertFalse(hand.move(-i * 15f, 0f, 480 + i * 50L, 120f))
        assertFalse(hand.shouldDampen(730))
        hand.start(100f, 0f, 740L)
        assertFalse(hand.shouldDampen(740))
        for (i in 10..13) assertEquals(i == 13, sweep(i))
    }

    @Test fun speciesHaveDistinctBoundedResponsesInBothStages() {
        for (stage in PetStage.entries) {
            val traces = PetType.entries.map { pet ->
                val carry = CarryMotion(pet, stage)
                carry.begin(0f, 0f, 0)
                val trace = (1..80).map { tick ->
                    carry.move(sin(tick * .44f) * 55f, 0f, tick * 20L, 115f)
                    carry.advance(.02f)
                    assertTrue(abs(carry.tilt) <= 21f && abs(carry.lift) < .06f)
                    Triple(carry.frame, carry.tilt, carry.lift)
                }
                assertTrue("$pet $stage", trace.distinct().size >= 2)
                if (pet == PetType.CORGI) assertTrue(trace.any { it.first == 22 })
                carry.advance(.05f, 0f)
                assertEquals(0f, carry.tilt, .001f)
                assertEquals(0f, carry.lift, .001f)
                trace
            }
            assertEquals(PetType.entries.size, traces.distinct().size)
        }
    }

    @Test fun mentaKeepsHerHeadOnOneSideUntilTravelIsSustained() {
        val snake = CarryMotion(PetType.MENTA, PetStage.ADULT)
        snake.begin(0f, 0f, 0L)
        for (i in 1..70) {
            snake.move(55f * sin(i * .44f), 0f, i * 20L, 110f)
            snake.advance(.02f)
            assertTrue(snake.frame in 4..7)
        }
        for (i in 71..100) {
            snake.move(-15f * (i-70), 0f, i * 20L, 110f)
            snake.advance(.02f)
        }
        assertTrue(snake.frame in 8..11)
    }

    @Test fun articulatedCarryAndLandingNeverInvertAMeshTriangle() {
        val stride = (BodyRig.GRID + 1) * 2
        for (stage in PetStage.entries) for (frame in listOf(0, 22)) {
            val motion = BodyMotion(PetType.CORGI, stage)
            val rig = BodyRig.create(PetType.CORGI, stage, frame)
            val v = rig.vertices
            fun cross(i: Int, a: Int, b: Int) = (v[a] - v[i]) * (v[b+1] - v[i+1]) -
                (v[b] - v[i]) * (v[a+1] - v[i+1])
            for (gesture in listOf("brace", "carry", "land")) for (tick in 0..180) {
                motion.sample(frame, tick / 60f, 100, 100, gesture)
                rig.pose(motion)
                for (y in 0 until BodyRig.GRID) for (x in 0 until BodyRig.GRID) {
                    val i = y * stride + x * 2
                    val j = i + stride + 2
                    if (cross(i, i + 2, j) <= 0f || cross(i, j, i + stride) <= 0f)
                        fail("$stage $frame $gesture $tick ($x, $y)")
                }
            }
        }
    }

    @Test fun edgeReturnIsContinuousOnAllSidesAndCanBeInterrupted() {
        val bounds = PetBounds(0, 840, 88, 2024)
        for (hz in listOf(20, 60, 120)) for ((x,y) in listOf(420 to 1014, 600 to 1100, 350 to 282, 470 to 1820)) {
            var body = PhysicsBody(x.toFloat(), y.toFloat(), 0f, 0f)
            val target = PetPhysics.snapToNearestEdge(body, bounds)
            var landed = false
            for (i in 0..hz * 2) {
                val result = PetPhysics.step(body, 1f / hz, bounds, PhysicsProfile.EDGE)
                val next = result.body
                assertTrue(abs(next.x-body.x) + abs(next.y-body.y) <= 1.16f * bounds.width / hz)
                assertTrue(abs(next.x-target.x) <= abs(body.x-target.x))
                assertTrue(abs(next.y-target.y) <= abs(body.y-target.y))
                if (i == 1) {
                    val thrown = PetPhysics.step(next.copy(velocityX = 600f), 1f / hz, bounds, PhysicsProfile.EDGE)
                    assertTrue(thrown.body.x > next.x)
                }
                body = next
                if (result.event == PhysicsEvent.SETTLED) {
                    landed = true
                    break
                }
            }
            assertTrue(landed)
            assertEquals(target, body)
        }
    }

    @Test fun mokiStartsAtTheFingerAndOnlyFliesAfterAnActualThrow() {
        for (x in listOf(120f, 540f, 950f)) {
            val moki = MokiMotionController(3f)
            moki.updateViewport(1080, 2412, 240f)
            moki.startDrag(x, 1000f)
            moki.returnToEdge()
            assertEquals(MokiMode.LANDING, moki.mode)
            assertEquals(x, moki.getPose().x, .01f)
            repeat(28) {
                val old = moki.getPose()
                val next = moki.update(1f / 60)
                assertTrue(abs(next.x - old.x) < 30f)
                assertEquals(1000f, next.y, .01f)
            }
            assertEquals(MokiMode.PERCH, moki.mode)
            moki.startDrag(x, 1000f)
            moki.releaseDrag(1100f, -300f)
            assertEquals(MokiMode.FLING, moki.mode)
        }
    }
}
