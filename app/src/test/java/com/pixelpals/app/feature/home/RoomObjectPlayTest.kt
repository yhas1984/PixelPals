package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class RoomObjectPlayTest {
    @Test fun allSlotsCanBeReachedAndTheObjectResettles() {
        for (pet in PetType.entries) for (stage in PetStage.entries) {
            for (row in 0 until HomeGrid.ROWS) for (col in 0 until HomeGrid.COLUMNS) {
                val slot = HomeDecorationEntity(pet.name.lowercase(), "ball", col, row)
                val play = RoomObjectPlay(slot, pet, stage)
                val motion = CompanionMotion()
                val web = TelaHomeWeb()
                val size = if (stage == PetStage.BABY) 175f else 235f
                play.approach(motion, listOf(slot), size)
                var moved = false
                var done = false
                for (tick in 1..500) {
                    done = play.advance(.05f, motion, web, 1f, size)
                    if (play.pose.active) {
                        if (pet == PetType.TELA) {
                            assertTrue(web.atRestingNode)
                            assertTrue(web.y <= play.ground - 172f)
                        } else {
                            assertEquals(CompanionActivity.OBSERVE, motion.activity)
                            assertEquals(motion.x > play.center, motion.isFacingLeft)
                            assertEquals(play.ground, motion.y, 2f)
                        }
                        assertTrue(play.center + play.dx in 73f..927f)
                        if (abs(play.rotation) + abs(play.dy) > 3f) moved = true
                    } else if (!done) {
                        assertEquals(0f, play.dx, 0f)
                        assertEquals(0f, play.dy, 0f)
                    }
                    if (done) break
                }
                assertTrue("$pet $stage $col,$row", done && moved)
                assertEquals(0f, play.dx, .01f)
                assertEquals(0f, play.dy, .01f)
                assertEquals(0f, play.rotation % 360f, .01f)
            }
        }
    }

    @Test fun prefersLearnedItemsButExploresAndIgnoresMissingOnes() {
        val choices = RoomToyChoice(PetType.TARO, PetStage.ADULT)
        val toys = listOf("yarn", "ball", "pinwheel").mapIndexed { i, id -> HomeDecorationEntity("taro", id, i, 2) }
        repeat(2) { assertEquals(toys.first(), choices.choose(toys, "yarn", "ball")) }
        assertEquals(toys[1], choices.choose(toys, "yarn", "ball"))
        assertEquals(toys[2], choices.choose(toys.drop(1), "yarn", null))
        assertNull(choices.choose(emptyList(), "yarn", "ball"))
        assertTrue(choices.remaining > 0f)
    }

    @Test fun smallerImpulseForBabiesAndNoTranslationOfThePinwheelStand() {
        fun peak(pet: PetType, stage: PetStage): Float {
            val play = RoomObjectPlay(HomeDecorationEntity(pet.name.lowercase(), "ball", 3, 1), pet, stage)
            val motion = CompanionMotion()
            val web = TelaHomeWeb()
            play.approach(motion, listOf(play.item), 190f)
            var peak = 0f
            repeat(400) {
                val complete = play.advance(.05f, motion, web, 1f, 190f)
                if (play.spinning) {
                    assertEquals(0f, play.dx, 0f)
                    assertEquals(0f, play.dy, 0f)
                }
                peak = maxOf(peak, abs(play.rotation), abs(play.dy))
                if (complete) return peak
            }
            error("Unfinished visit")
        }
        for (pet in PetType.entries) assertTrue(pet.name, peak(pet, PetStage.BABY) < peak(pet, PetStage.ADULT))
    }
}
