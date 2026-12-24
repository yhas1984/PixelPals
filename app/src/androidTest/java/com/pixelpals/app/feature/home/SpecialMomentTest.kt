package com.pixelpals.app.feature.home

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.LocalDate
import java.time.ZoneId
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpecialMomentTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private fun time(ago: Int, hour: Int = 14): Long = LocalDate.of(2026, 12, 12).minusDays(ago.toLong())
        .atTime(hour, 15).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var now = time(0)
    private fun visit(pet: PetType): CompanionMemory = CompanionMemory(pet, CompanionPreferences(context)) { now }
    private fun status(pet: PetType) = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 35,
        PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
    private fun controller(pet: PetType) = CompanionInitiative(pet, InvitationMemory(), { 0L }, { 14 })
    private fun remember(pet: PetType, days: Int, action: CareSceneAction) {
        val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
        CompanionResponses(store, pet) { time(days) }.remember(CareSceneOrigin.OVERLAY, action, false)
    }

    @After fun cleanup() = context.clearPreferences()

    @Test fun oneCelebrationAcrossSurfacesWithNoInvitationOrCareAndNoRepeatAfterRestart() {
        for (pet in pets) {
            val home = CompanionHomeEntity(pet.name.lowercase(), adoptedAt = time(7))
            val first = visit(pet)
            val snapshot = status(pet)
            val room = controller(pet)
            repeat(220) { room.advance(.1f, snapshot, home, false, first) }
            assertNull(first.active)
            room.advance(.1f, snapshot, home, true, first)
            assertEquals(SpecialMoment(SpecialKind.ANNIVERSARY, 7), first.active?.special)
            assertTrue(first.active!!.text(context, pet).contains("7"))
            assertNull(room.active)
            assertNull(visit(pet).chooseSpecial(home, snapshot))
            repeat(34) { first.advanceGreeting(.1f, snapshot, true, false) }
            assertNull(first.active)
            assertTrue(first.history.isEmpty())
            assertNull(CompanionPreferences(context).habits(pet).current(now))
        }
    }

    @Test fun anOldGameIsOfferedOnlyOnceAndRecentHandsOnPlayCountsEvenOutsideTheJournal() {
        for (pet in pets) {
            now = time(0)
            val id = pet.name.lowercase()
            val games = listOf(6, 9).map { CompanionJournalEntity("play$it", id, "care", "PLAY", time(it)) }
            val home = CompanionHomeEntity(id, adoptedAt = time(22))
            val first = visit(pet).apply { history = games }
            val prompt = controller(pet)
            val snapshot = status(pet)
            repeat(210) { prompt.advance(.1f, snapshot, home, true, first) }
            assertTrue(prompt.isRediscovery)
            assertEquals(Invitation.GAME, prompt.active)
            assertNull(first.active)
            prompt.reset()
            assertFalse(prompt.isRediscovery)
            now = time(-3)
            val second = visit(pet).apply { history = games }
            assertNotEquals(SpecialKind.REDISCOVER, second.chooseSpecial(home, snapshot)?.kind)
            second.history = games + CompanionJournalEntity("new", id, "care", "PLAY", time(2))
            assertEquals(SpecialKind.REDISCOVER, second.chooseSpecial(home, snapshot)?.kind)
            remember(pet, -2, CareSceneAction.PLAY)
            assertNotEquals(SpecialKind.REDISCOVER, second.chooseSpecial(home, snapshot)?.kind)
        }
    }

    @Test fun rediscoveryChangesHostWithoutChangingItsDeadlineOrGrantingAnotherOffer() {
        for (pet in pets) {
            val session = InvitationMemory()
            var elapsed = 0L
            val source = CompanionInitiative(pet, session, { elapsed }, { 14 })
            val id = pet.name.lowercase()
            val home = CompanionHomeEntity(id, adoptedAt = time(22))
            val first = visit(pet).apply {
                history = listOf(6, 9).map { CompanionJournalEntity("play$it", id, "care", "PLAY", time(it)) }
            }
            repeat(210) { source.advance(.1f, status(pet), home, true, first, CareSceneOrigin.ROOM, true) }
            assertTrue(source.isRediscovery)
            val ticket = requireNotNull(source.story).ticket
            source.handOff()
            source.reset()
            elapsed += 1000L
            val target = CompanionInitiative(pet, session, { elapsed }, { 14 })
            target.advance(.05f, status(pet), home, true, visit(pet), CareSceneOrigin.OVERLAY, true)
            assertTrue(target.resumedStory && target.isRediscovery)
            assertEquals(ticket.deadline, target.story?.ticket?.deadline)
            assertFalse(source.acceptsStory(ticket.id, status(pet)))
            assertTrue(target.acceptsStory(ticket.id, status(pet)))
            target.reset()
            assertNull(visit(pet).chooseSpecial(home, status(pet)))
        }
    }

    @Test fun aRestoredGameDoesNotInheritThePreviousHouseholdsSpecials() {
        val prefs = CompanionPreferences(context)
        for (pet in PetType.entries) prefs.specialMoments(pet).markShown(SpecialMoment(SpecialKind.AFFECTION), now)
        prefs.restoreEmotions(emptyList(), now)
        for (pet in PetType.entries) {
            val home = CompanionHomeEntity(pet.name.lowercase(), adoptedAt = time(7))
            assertEquals(SpecialKind.ANNIVERSARY, visit(pet).chooseSpecial(home, status(pet))?.kind)
        }
    }

    @Test fun quietMomentsUseOneCalendarAcrossStagesAndWaitForReadiness() {
        for (pet in PetType.entries.filterNot { it in pets }) {
            val id = pet.name.lowercase()
            for (kind in SpecialKind.entries) {
                val home = CompanionHomeEntity(id, adoptedAt = time(if (kind == SpecialKind.ANNIVERSARY) 7 else 22))
                val current = visit(pet)
                if (kind == SpecialKind.REDISCOVER) {
                    current.history = listOf(6, 9).map { CompanionJournalEntity("play$it", id, "care", "PLAY", time(it)) }
                }
                assertNull(current.claimInstinctRecall(PetStage.BABY, 20, home, status(pet)))
                assertNull(current.claimInstinctRecall(PetStage.BABY, 80, home, status(PetType.CORGI)))
                assertEquals("$pet", kind, current.claimInstinctRecall(PetStage.BABY, 80, home, status(pet))?.special)
                assertNull(visit(pet).claimInstinctRecall(PetStage.ADULT, 80, home, status(pet)))
                context.clearPreferences()
            }
        }
    }

    @Test fun learnedRestAndRecentCareTakePriorityAndOtherPetsCannotClaimAGift() {
        val pet = PetType.LUMI
        val home = CompanionHomeEntity("lumi", adoptedAt = time(30))
        val current = visit(pet)
        val snapshot = status(pet)
        assertNull(current.chooseSpecial(home.copy(petId = "ginger"), snapshot))
        assertNull(current.chooseSpecial(home.copy(adoptedAt = 0L), snapshot))
        assertEquals(SpecialMoment(SpecialKind.ANNIVERSARY, 30),
            visit(PetType.TARO).chooseSpecial(home.copy(petId = "taro"), status(PetType.TARO)))
        now = time(0, 23)
        assertNull(current.chooseSpecial(home, snapshot))
        now = time(0)
        for (day in 3 downTo 1) remember(pet, day, CareSceneAction.REST)
        val controller = controller(pet)
        repeat(300) { controller.advance(.1f, snapshot, home, true, current) }
        assertNull(controller.active)
        assertNull(current.active)
        remember(pet, 0, CareSceneAction.PET)
        assertNull(current.chooseSpecial(home, snapshot))
    }
}
