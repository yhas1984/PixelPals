package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BodyMotion
import com.pixelpals.app.core.motion.BodyRig
import com.pixelpals.app.core.stage.PetStage
import org.junit.Assert.*
import org.junit.Test

class ContextReactionsTest {
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private fun actor(pet: PetType, stage: PetStage = PetStage.ADULT): ContextReactions =
        requireNotNull(ContextReactions.create(pet, stage))

    private fun ContextReactions.tick(now: Long, hour: Int = 12, free: Boolean = true,
        energy: Int = 90, bond: Int = 60, profile: LearnedPersonality = LearnedPersonality.initial): ContextPose? =
        advance(.1f, now, hour, free, energy, bond, profile)

    @Test fun welcomeUsesSpeciesAndExpiresWhileBusy(): Unit {
        assertNull(ContextReactions.create(PetType.TARO, PetStage.ADULT))
        for ((i, pet) in pets.withIndex()) for (stage in PetStage.entries) {
            val actor = actor(pet, stage)
            actor.unlocked(0)
            assertNull(actor.tick(30, free = false))
            assertNull(actor.tick(6_001))
            actor.unlocked(7_000)
            assertEquals(listOf(ContextPose.INVITE, ContextPose.CURIOUS, ContextPose.GREET)[i], actor.tick(7_100))
            actor.leave()
            actor.unlocked(10_000)
            assertNull(actor.tick(10_001))
            actor.unlocked(98_000)
            assertNotNull(actor.tick(98_001))
        }
    }

    @Test fun repeatedCaressesBuildUpWithoutRetriggeringOnEveryMove(): Unit {
        for (pet in pets) {
            val actor = actor(pet)
            actor.stroke(0L, true)
            actor.tick(1)
            assertEquals(ContextCue.STROKE, actor.active)
            actor.stroke(90L, true)
            assertNull(actor.tick(110))
            actor.stroke(450L, true)
            assertNotNull(actor.tick(460))
            assertTrue(actor.isCuddling)
            actor.stroke(800L, true)
            assertNull(actor.tick(820))
            actor.leave()
            actor.stroke(5_000L, false)
            assertNull(actor.tick(5_100))
            actor.stroke(9_000L, false)
            assertNotNull(actor.tick(9_100))
            assertTrue(actor.isCuddling)
        }
    }

    @Test fun cooldownAfterPlayWaitsForCelebrationAndRespectsSleep(): Unit {
        for ((i, pet) in pets.withIndex()) {
            val actor = actor(pet)
            actor.afterPlay(0L, true)
            repeat(20) { assertNull(actor.tick(it * 100L)) }
            repeat(9) { assertNull(actor.tick(2000L + it * 100L, free = false)) }
            assertEquals(listOf(ContextPose.REST, ContextPose.GROOM, ContextPose.GLOW)[i], actor.tick(3_000))
            actor.afterPlay(5_000L, false)
            assertNull(actor.tick(5_001, energy = 25))
            repeat(30) { assertNull(actor.tick(5_100 + it * 100L)) }
            assertNull(actor.active)
        }
    }

    @Test fun quietHoursAllowOneGoodnightAndNoAttentionLoop(): Unit {
        val actor = actor(PetType.LUMI)
        val night = (0..1600).mapNotNull { actor.tick(it * 100L, hour = 23) }
        assertEquals(listOf(ContextPose.GLOW), night)
        assertTrue(actor.glow < .6f)
        assertNull(actor.tick(170_000L, hour = 6))
        assertEquals(1f, actor.glow, .001f)
        val normal = (0..800).mapNotNull { actor.tick(171_000L + it * 100L) }
        assertEquals(listOf(ContextPose.GLOW), normal)
    }

    @Test fun familiarityAgeAndTemperamentChangeAttention(): Unit {
        val playful = LearnedPersonality(Temperament.PLAYFUL, 7, .8f, .1f, .1f)
        val baby = actor(PetType.CORGI, PetStage.BABY)
        val adult = actor(PetType.CORGI)
        val response = (0..450).mapNotNull { baby.tick(it * 100L, bond = 95, profile = playful) }
        assertEquals(listOf(ContextPose.INVITE), response)
        repeat(451) { assertNull(adult.tick(it * 100L, bond = 12, profile = playful)) }
        adult.unlocked(46_000)
        assertEquals(ContextPose.LOOK, adult.tick(46_100L, energy = 40))
        assertTrue(baby.strength > adult.strength)
    }

    @Test fun familiarPlacesStayWithinReachAndDoNotMoveASettledPet(): Unit {
        val dog = actor(PetType.CORGI)
        dog.unlocked(1L)
        dog.tick(2L)
        assertEquals(.56f, requireNotNull(dog.destination(.4f, .8f)), .001f)
        assertNull(dog.destination(.42f, null))
        val cat = actor(PetType.GINGER)
        repeat(130) { cat.tick(it * 100L, hour = 23) }
        assertEquals(.12f, requireNotNull(cat.destination(.5f, .25f)), .001f)
        assertNull(cat.destination(.84f, null))
        cat.leave()
        assertNull(cat.destination(.5f, .25f))
    }

    @Test fun carryingMovesPawsOnlyWhileOffTheGroundAndKeepsTheMeshOriented(): Unit {
        for (pet in pets.take(2)) for (stage in PetStage.entries) {
            val frame = if (pet == PetType.CORGI) 0 else 15
            val rig = BodyRig.create(pet, stage, frame)
            val motion = BodyMotion(pet, stage)
            val stride = (BodyRig.GRID + 1) * 2
            val v = rig.vertices
            var moved = false
            for (tick in 1..220) {
                motion.sample(frame, tick / 60f, 100, 100, "carry")
                rig.pose(motion)
                moved = moved || kotlin.math.abs(motion.pawLift) > 8f
                for (y in 0 until BodyRig.GRID) for (x in 0 until BodyRig.GRID) {
                    val i = y * stride + x * 2
                    val j = i + stride + 2
                    fun cross(a: Int, b: Int): Float = (v[a] - v[i]) * (v[b+1] - v[i+1]) -
                        (v[b] - v[i]) * (v[a+1] - v[i+1])
                    assertTrue(cross(i + 2, j) > 0f && cross(j, i + stride) > 0f)
                }
            }
            assertTrue(moved)
            motion.sample(frame, .3f, 95, 80)
            assertEquals(0f, motion.pawLift, .001f)
        }
        val fox = actor(PetType.LUMI)
        fox.drag(300f, .05f)
        fox.drag(150f, .05f)
        assertFalse(fox.trailingLeft)
        fox.drag(205f, .05f)
        assertTrue(fox.trailingLeft)
        fox.leave()
        assertEquals(0f, fox.dragSeconds, 0f)
    }
}
