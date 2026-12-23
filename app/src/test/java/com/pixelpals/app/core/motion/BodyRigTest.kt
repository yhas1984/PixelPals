package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class BodyRigTest {
    private val poses = mapOf(PetType.CORGI to listOf(0, 2, 22), PetType.GINGER to listOf(0, 16),
        PetType.LUMI to listOf(0, 1, 2, 3, 24, 25, 26, 27))

    @Test fun allJointsMaintainWindingAndLeavePawsOnTheirOriginalPixels() {
        val failures = mutableListOf<String>()
        val stride = (BodyRig.GRID + 1) * 2
        val step = BodyRig.SIZE / BodyRig.GRID
        for ((pet, frames) in poses) for (stage in PetStage.entries) for (frame in frames) {
            val motion = BodyMotion(pet, stage)
            val rig = BodyRig.create(pet, stage, frame)
            val points = rig.vertices
            var moved = false
            var minArea = Float.MAX_VALUE
            val gestures = when {
                pet == PetType.CORGI && frame == 0 -> listOf(null, "launch", "bow", "wag")
                pet == PetType.GINGER && frame == 0 -> listOf(null, "tail", "ear")
                else -> listOf(null)
            }
            val needs = if (frame == 0) listOf("sniff", "shake", "drowsy") else emptyList()
            for (gesture in gestures + needs) for (tick in 0..216) {
                motion.sample(frame, tick / 60f, 100, 100, gesture)
                rig.pose(motion)
                for (y in 0..BodyRig.GRID) for (x in 0..BodyRig.GRID) {
                    val i = y * stride + 2 * x
                    val shift = abs(points[i] - x * step) + abs(points[i + 1] - y * step)
                    if (y * step >= 320f) assertEquals(0f, shift, .001f)
                    if (pet == PetType.CORGI && frame == 0 && y * step >= 304f) {
                        assertEquals("Standing paws moved at $stage $gesture", 0f, shift, .001f)
                    }
                    if (shift > 4f) moved = true
                    if (x != BodyRig.GRID && y != BodyRig.GRID) {
                        val j = i + stride + 2
                        minArea = minOf(minArea, cross(points, i, i + 2, j), cross(points, i, j, i + stride))
                    }
                }
            }
            assertTrue("$pet $stage $frame frozen", moved)
            if (minArea <= step * step * .15f) failures.add("$pet $stage $frame triangle area $minArea")
        }
        assertTrue(failures.joinToString(), failures.isEmpty())
    }

    private fun cross(p: FloatArray, origin: Int, x: Int, y: Int): Float =
        (p[x] - p[origin]) * (p[y + 1] - p[origin + 1]) - (p[y] - p[origin]) * (p[x + 1] - p[origin + 1])

    @Test fun expressionsAreDeterministicAndRespondToEnergyBondAndStage() {
        for (pet in poses.keys) {
            val motion = BodyMotion(pet, PetStage.ADULT)
            motion.sample(0, .8f, 100, 100)
            val nod = motion.nod
            val breath = motion.breath
            motion.sample(0, .8f, 40, 10)
            assertTrue(abs(nod) > abs(motion.nod))
            assertTrue(breath > motion.breath)
            motion.sample(0, .8f, 100, 100)
            assertEquals(nod, motion.nod, 0f)
            val baby = BodyMotion(pet, PetStage.BABY)
            baby.sample(0, .8f, 100, 100)
            assertNotEquals(baby.breath, breath, .01f)
        }
    }

    @Test fun blinkIsBriefAndDoesNotHoldAcrossTheLoopBoundary() {
        val indices = (0 until 360).map { BodyMotion.lumiIdleFrame(it / 100f) }
        assertEquals(18, indices.count { it == 2 })
        assertEquals(listOf(0, 1, 2, 3), indices.distinct())
        assertEquals(0, BodyMotion.lumiIdleFrame(3.61f))
        val greeting = (0 until 360).map { BodyMotion.lumiGreetingFrame(it / 100f) }
        assertEquals(18, greeting.count { it == 1 })
        assertEquals(90, greeting.count { it == 2 })
        assertEquals(3, greeting.last())
    }
}
