package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class TaroPinwheelPlayTest {
    @Test fun wheelsStayPlantedAndRespondOnlyOnceAcrossTheWholeRoom() {
        for (stage in PetStage.entries) for (toy in listOf("ball", "pinwheel"))
            for (row in 0 until HomeGrid.ROWS) for (col in 0 until HomeGrid.COLUMNS)
                for (answer in listOf(false, true)) {
                    val item = HomeDecorationEntity("taro", toy, col, row)
                    val play = RoomObjectPlay(item, PetType.TARO, stage)
                    val wheel = requireNotNull(play.pinwheel)
                    val motion = CompanionMotion()
                    val web = TelaHomeWeb()
                    val size = if (stage == PetStage.BABY) 214.6f else 290f
                    play.approach(motion, listOf(item), size)
                    val frames = mutableSetOf<Int>()
                    var previous = 0f
                    var complete = false
                    var invited = false
                    for (tick in 1..900) {
                        val dt = if (tick % 2 == 0) .083f else .03f
                        complete = play.advance(dt, motion, web, 1f, size)
                        assertEquals(0f, play.dx, 0f)
                        assertEquals(0f, play.dy, 0f)
                        assertTrue(abs(play.rotation) >= previous)
                        previous = abs(play.rotation)
                        if (wheel.seconds < .98f) assertEquals(0f, play.rotation, 0f)
                        if (complete) break
                        if (!play.pose.active) continue
                        frames.add(wheel.frame)
                        assertTrue((wheel.hubX - motion.x) * wheel.side > size * .5f)
                        assertEquals(wheel.offering, wheel.invitationLabel != null)
                        assertFalse(wheel.invitationContains(wheel.hubX + 95f, wheel.hubY))
                        if (wheel.offering) {
                            invited = true
                            assertTrue(wheel.invitationContains(wheel.hubX, wheel.hubY))
                            if (answer) assertTrue(wheel.answerInvitation())
                        } else assertFalse(wheel.answerInvitation())
                    }
                    assertTrue("$stage $item $frames", invited && complete && frames.containsAll(listOf(16, 24, 25)))
                    assertEquals(answer && stage == PetStage.BABY, 19 in frames && 20 in frames && 23 in frames)
                    assertEquals(answer && stage == PetStage.ADULT, 29 in frames)
                    assertEquals((if (stage == PetStage.BABY) 360f else 720f) + (if (answer) 720f else 0f), previous, .001f)
                    assertFalse(wheel.answerInvitation())
                    assertEquals(0f, play.lean, .001f)
                }
    }

    @Test fun aLateTapHasTimeToCoastAndNeverRestartsTheVisit() {
        for (stage in PetStage.entries) {
            val pose = HabitatEncounter(PetType.TARO, stage)
            val wheel = TaroPinwheelPlay(stage, 400f, 500f, true, pose)
            pose.beginContact(600f, 554f, 290f, true)
            repeat(41) { wheel.advance(wheel.duration / 68f) }
            val old = wheel.rotation
            assertTrue(wheel.answerInvitation())
            assertEquals(old, wheel.rotation, 0f)
            repeat(30) {
                wheel.advance(.10f)
                assertFalse(wheel.answerInvitation())
            }
            assertFalse(pose.active)
            assertEquals(old - 720f, wheel.rotation, .01f)
            assertEquals(0, wheel.frame)
        }
    }

    @Test fun aSpontaneousGameCanBeAnsweredAndReleasesItsToyWhenInterrupted() {
        for (stage in PetStage.entries) for (remove in listOf(false, true)) {
            val motion = CompanionMotion().apply { finishExcursion(false, 500f, 560f) }
            val clock = requireNotNull(InstinctClock.create(PetType.TARO, SeededPetRandom(4)))
            val action = HomeInstinct(PetType.TARO, stage, motion, clock)
            val items = listOf(HomeDecorationEntity("taro", "pinwheel", 0, 0))
            var answered = false
            for (tick in 1..900) {
                action.advance(.05f, true, if (answered && remove) emptyList() else items, 1f)
                if (answered && !action.active) break
                val wheel = action.wheelPlay?.pinwheel ?: continue
                assertEquals(wheel.frame, action.frame)
                if (wheel.offering) {
                    assertFalse(answered)
                    answered = wheel.answerInvitation()
                }
            }
            assertTrue(answered)
            assertFalse(action.active)
            assertNull(action.wheelPlay)
            if (!remove) {
                assertEquals(500f, motion.x, .1f)
                assertEquals(560f, motion.y, .1f)
            }
        }
    }

    @Test fun otherToysAndPetsKeepTheirOwnGestures() {
        for (pet in PetType.entries) for (id in listOf("ball", "pinwheel", "yarn", "star_toy")) {
            val toy = HomeDecorationEntity(pet.name.lowercase(), id, 1, 0)
            val play = RoomObjectPlay(toy, pet, PetStage.ADULT)
            assertEquals(pet == PetType.TARO && (id == "ball" || id == "pinwheel"), play.pinwheel != null)
        }
    }
}
