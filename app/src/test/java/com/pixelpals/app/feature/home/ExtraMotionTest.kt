package com.pixelpals.app.feature.home

import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import org.junit.Assert.*
import org.junit.Test

class ExtraMotionTest {
    private val touch = Cosmetic("touch_bloom", "", "", "a", CosmeticEffect.TouchEffect(CosmeticEffect.Touch.BLOOM))
    private val honey = Cosmetic("trail_honey", "", "", "b", CosmeticEffect.TrailEffect(CosmeticEffect.Trail.HONEY))
    private val effects = CosmeticEquipment(touch = touch, trail = honey)
    private val motion = ExtraMotion().apply { configure(effects) }

    @Test fun compatibleWithEveryPriorSlotAndBothClothingStates() {
        val tint = Cosmetic("tint", "", "", "c", CosmeticEffect.TintEffect())
        val floating = Cosmetic("float", "", "", "d", CosmeticEffect.FloatEffect("*"))
        val aura = Cosmetic("aura", "", "", "e", CosmeticEffect.AuraEffect("*"))
        val outfit = CosmeticEquipment(tint, floating).equip(honey).equip(touch)
        assertEquals(effects, outfit.visible(true))
        assertEquals(CosmeticEquipment(tint, floating), outfit.remove(honey.id).remove(touch.id))
        assertEquals(effects.equip(aura), outfit.equip(aura).visible(true))
        assertEquals(outfit, outfit.visible(false))
        assertThrows(IllegalArgumentException::class.java) { CosmeticEquipment(animated = touch) }
    }

    @Test fun emitsOnceAndExpiresEvenWithoutAnAnimationLoop() {
        assertFalse(motion.trigger(CosmeticEffect.Trigger.TAP, false, 10))
        assertFalse(motion.active(10))
        assertTrue(motion.trigger(CosmeticEffect.Trigger.STROKE, true, 50))
        assertEquals(-1f, motion.side)
        assertEquals(.5f, motion.progress(400), .001f)
        assertFalse(motion.active(750))
        motion.configure(effects.copy(touch = null))
        assertFalse(motion.active(60))
    }

    @Test fun frameAfterInputCannotRollBackTheCometOrMissTheFirstPetal() {
        val comet = Cosmetic("trail_comet", "", "", "c", CosmeticEffect.TrailEffect(CosmeticEffect.Trail.COMET))
        motion.configure(effects.copy(trail = comet))
        motion.sample(0f, 20f, 100f, 940L)
        motion.sample(14f, 20f, 100f, 990L)
        assertTrue(motion.trigger(CosmeticEffect.Trigger.STROKE, true, 1_005L))
        val stamp = motion.frameTime(1_000L)
        assertEquals(1_005L, stamp)
        assertEquals(0f, motion.progress(stamp))
        repeat(3) { motion.sample(14f, 20f, 100f, motion.frameTime(1_000L)) }
        assertEquals(1, motion.count)
        assertEquals(990L, motion.timestamps[0])
        val end = motion.frameTime(1_705L)
        motion.sample(14f, 20f, 100f, end)
        assertEquals(0, motion.count)
        assertFalse(motion.active(end))
        motion.reset()
        assertEquals(42L, motion.frameTime(42L))
    }

    @Test fun boundedTrailRejectsRestJitterReversalAndTeleport() {
        repeat(50) { motion.sample(2f * (it % 2), 10f, 100f, it * 16L) }
        assertEquals(0, motion.count)
        repeat(7) { motion.sample(it * 15f, 10f, 100f, 800L + it * 16) }
        assertEquals(3, motion.count)
        assertEquals(75f, motion.xs[0])
        motion.sample(78f, 10f, 100f, 920)
        assertEquals(0, motion.count)
        motion.sample(62f, 10f, 100f, 940)
        assertEquals(-1f, motion.direction)
        motion.sample(900f, 10f, 100f, 960)
        assertFalse(motion.active(960))
        motion.sample(916f, 10f, 100f, 1000)
        assertTrue(motion.active(1000))
        motion.sample(930f, 10f, 100f, 2000)
        assertFalse(motion.active(2000))
    }

    @Test fun reconstructingAnActorFromSubpixelBoundsKeepsItsHistory() {
        motion.sample(500f, 600f, 175.2f, 0)
        motion.sample(522f, 600f, 175.20001f, 33)
        assertEquals(1, motion.count)
        motion.sample(544f, 600f, 240f, 66)
        assertEquals(0, motion.count)
    }

    @Test fun refreshStageChangeOrCancellationCannotReplayAnOldEffect() {
        motion.trigger(CosmeticEffect.Trigger.STROKE, true, 50)
        motion.sample(0f, 0f, 100f, 50)
        motion.sample(20f, 0f, 100f, 70)
        motion.reset()
        assertFalse(motion.active(80))
        motion.sample(200f, 200f, 150f, 120)
        assertFalse(motion.active(120))
    }
}
