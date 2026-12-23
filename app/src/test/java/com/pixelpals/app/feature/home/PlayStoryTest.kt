package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.Assert.*
import org.junit.Test

class PlayStoryTest {
    private val poses = mapOf(
        PetType.CORGI to listOf(ContextPose.SNIFF, ContextPose.INVITE, ContextPose.LOOK, null),
        PetType.GINGER to listOf(ContextPose.WATCH, ContextPose.TAIL, ContextPose.STALK, null),
        PetType.LUMI to listOf(ContextPose.SPARK, ContextPose.MAGIC, ContextPose.GLOW, null)
    )
    private val surfaces = listOf(CareSceneOrigin.ROOM, CareSceneOrigin.OVERLAY)
    private val beats = listOf(0L, 1800L, 4100L, 9600L)
    private var now = 0L

    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    private fun start(pet: PetType, surface: CareSceneOrigin, memory: InvitationMemory = InvitationMemory()): CompanionInitiative {
        now = 0
        val controller = CompanionInitiative(pet, memory, { now }, { 17 })
        repeat(205) { controller.advance(.1f, status(pet), null, false) }
        controller.advance(.1f, status(pet), null, true, surface = surface, storyAvailable = true)
        assertNotNull(controller.story)
        return controller
    }

    @Test fun stepsAreDeliveredOnceAndIgnoringClosesExactlyOnce() {
        for ((pet, sequence) in poses) for (surface in surfaces) for (stage in PetStage.entries) {
            val controller = start(pet, surface)
            for ((i, time) in beats.withIndex()) {
                now = time
                assertNull(controller.gamePose(stage, LearnedPersonality.initial, false))
                assertEquals(sequence[i], controller.gamePose(stage, LearnedPersonality.initial, true))
                assertEquals(StoryStep.entries[i], controller.story?.step)
                assertNull(controller.gamePose(stage, LearnedPersonality.initial, true))
            }
            now = CompanionInitiative.RESPONSE_MS
            assertFalse(controller.acceptsStory(controller.story!!.ticket.id, status(pet)))
            repeat(2) {
                controller.advance(.1f, status(pet), null, false, surface = surface, storyAvailable = true)
                assertEquals(it == 0, controller.gameTimedOut)
                assertNull(controller.story)
                assertNull(controller.active)
            }
        }
    }

    @Test fun acceptingCancellingOrLosingTheToyAtAnyBeatInvalidatesAllOldTouches() {
        for (pet in poses.keys) for (surface in surfaces) for (time in beats) for (exit in 0..2) {
            val controller = start(pet, surface)
            now = time
            val id = controller.story!!.ticket.id
            assertTrue(controller.acceptsStory(id, status(pet)))
            assertFalse(controller.acceptsStory(id + 1, status(pet)))
            when (exit) {
                0 -> controller.acknowledge()
                1 -> controller.reset()
                else -> controller.advance(.1f, status(pet), null, true, surface = surface, storyAvailable = false)
            }
            assertEquals(exit == 2, controller.gameTimedOut)
            assertFalse(controller.acceptsStory(id, status(pet)))
            assertNull(controller.active)
            assertNull(controller.story)
        }
    }

    @Test fun switchingHostsKeepsDeadlineAndSkipsMissedPosesEvenWhenSourceIsDisposedLate() {
        for (pet in poses.keys) for (surface in surfaces) {
            val other = surfaces.single { it != surface }
            val memory = InvitationMemory()
            val source = start(pet, surface, memory)
            val ticket = source.story!!.ticket
            val target = CompanionInitiative(pet, memory, { now }, { 17 })
            fun tick() = target.advance(.1f, status(pet), null, true, surface = other, storyAvailable = true)
            now = 4100
            tick()
            assertNull(target.story)
            source.handOff()
            assertFalse(source.acceptsStory(ticket.id, status(pet)))
            tick()
            source.reset()
            assertTrue(target.resumedStory)
            assertEquals(ticket.copy(surface = other), target.story?.ticket)
            assertTrue(target.acceptsStory(ticket.id, status(pet)))
            assertEquals(poses.getValue(pet)[2], target.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
            now = ticket.deadline
            tick()
            assertTrue(target.gameTimedOut)
        }
    }

    @Test fun twentyRecreationsKeepOneTicketAndNeverExtendTheResponseWindow() {
        for (pet in poses.keys) for (origin in surfaces) for (accept in listOf(false, true)) {
            val memory = InvitationMemory()
            var host = start(pet, origin, memory)
            val ticket = requireNotNull(host.story).ticket
            repeat(20) { index ->
                val old = host
                old.handOff()
                now += 350
                val surface = if (index % 2 == 0) surfaces.single { it != origin } else origin
                host = CompanionInitiative(pet, memory, { now }, { 17 })
                host.advance(.05f, status(pet), null, true, surface = surface, storyAvailable = true)
                old.reset()
                assertFalse(old.acceptsStory(ticket.id, status(pet)))
                assertEquals(ticket.copy(surface = surface), host.story?.ticket)
                assertTrue(host.acceptsStory(ticket.id, status(pet)))
            }
            if (accept) host.acknowledge()
            now = ticket.deadline
            repeat(2) { tick ->
                host.advance(.05f, status(pet), null, true, surface = origin, storyAvailable = true)
                assertEquals(!accept && tick == 0, host.gameTimedOut)
                assertFalse(host.acceptsStory(ticket.id, status(pet)))
                assertNull(host.story)
            }
        }
    }

    @Test fun missingSpaceOrLateTransferCannotLeaveAPendingRun() {
        for (pet in poses.keys) for (time in listOf(2000L, 9800L, 10001L)) {
            val memory = InvitationMemory()
            val source = start(pet, CareSceneOrigin.ROOM, memory)
            source.handOff()
            source.reset()
            now = time
            val target = CompanionInitiative(pet, memory, { now }, { 17 })
            target.advance(.1f, status(pet), null, true, surface = CareSceneOrigin.OVERLAY, storyAvailable = time > 2000)
            assertNull(target.active)
            assertEquals(time < 10000, target.gameTimedOut)
            assertNotNull(memory.stories.begin(pet, CareSceneOrigin.ROOM, now, false))
        }
    }

    @Test fun onlyFinishedDesktopGamesRememberOneResponse() {
        for (pet in listOf(PetType.CORGI, PetType.GINGER)) for (stage in PetStage.entries) {
            val daily = DailyRoutine(pet, stage)
            var callbacks = 0
            daily.answerToy(.96f, false) { callbacks++ }
            daily.interrupt()
            daily.advance(.1f, true, 80, LearnedPersonality.initial)
            assertNull(daily.next(.96f, null))
            daily.answerToy(.96f, false) { callbacks++ }
            assertTrue(daily.destination in 0f..0.95f)
            daily.advance(.1f, true, 80, LearnedPersonality.initial)
            if (pet == PetType.CORGI) assertEquals(RoutineStep.WALK, daily.next(.96f, null))
            assertEquals(RoutineStep.PLAY, daily.next(.96f, null))
            assertEquals(0, callbacks)
            assertEquals(RoutineStep.CONNECT, daily.next(.96f, null))
            repeat(3) { daily.next(.96f, null) }
            assertEquals(1, callbacks)
        }
    }
}
