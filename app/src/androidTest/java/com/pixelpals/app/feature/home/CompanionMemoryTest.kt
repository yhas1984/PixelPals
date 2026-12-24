package com.pixelpals.app.feature.home

import android.content.res.Configuration
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.database.AppDatabase
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionMemoryTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val prefs = CompanionPreferences(context)
    private val hour = 3_600_000L
    private var now = LocalDate.of(2026, 1, 21).atTime(10, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun session(pet: PetType = PetType.CORGI) = CompanionMemory(pet, CompanionPreferences(context)) { now }
    @After fun cleanup() = context.clearPreferences()

    @Test fun visitsAreSharedAcrossViewsAndNeverInferAbsenceFromAnEmptyOrFutureTimestamp() {
        val first = session()
        first.visit(.1f)
        assertNull(first.advance(.1f, true, 80))
        now += 5 * hour
        first.leave()
        assertEquals(now, prefs.lastSeen(PetType.CORGI))
        now += 4 * hour
        val room = session()
        assertTrue(room.hasLongAbsence())
        room.visit(.1f)
        assertNull(room.advance(.1f, false, 80))
        assertEquals(Reunion.HOURS, room.advance(.1f, true, 80)?.reunion)
        assertNull(room.advance(.1f, true, 80))
        repeat(65) { room.advance(.1f, true, 80) }
        assertNull(room.active)
        room.leave()
        val desktop = session()
        desktop.visit(.1f)
        assertNull(desktop.advance(.1f, true, 80))
        desktop.leave()
        now += 48 * hour
        val later = session()
        later.visit(.1f)
        assertEquals(MemoryCue(Reunion.DAYS, BondMoment.PET), later.advance(.1f, true, 80))
        assertEquals(0L, prefs.lastSeen(PetType.LUMI))
        now -= 72 * hour
        val corrected = session()
        corrected.visit(.1f)
        assertNull(corrected.advance(.1f, true, 80))
    }

    @Test fun socialAnswersPersonalizeReunionsWithoutOverridingLowEnergy() {
        val pet = PetType.LUMI
        repeat(2) {
            prefs.responses(pet).remember(com.pixelpals.app.core.care.scene.CareSceneOrigin.ROOM, CareSceneAction.PLAY, true)
        }
        for (energy in listOf(80, 35)) {
            prefs.markSeen(pet, now - 5 * hour)
            val visit = session(pet)
            visit.visit(.1f)
            val expected = if (energy > 50) BondMoment.PLAY else BondMoment.PET
            assertEquals(MemoryCue(Reunion.HOURS, expected), visit.advance(.1f, true, energy))
            visit.leave()
        }
        assertNull(session(PetType.CORGI).preferredResponse())
    }

    @Test fun lateOrDismissedGreetingsNeverResurfaceDuringTheSameVisit() {
        for (dismiss in listOf(false, true)) {
            prefs.markSeen(PetType.CORGI, now - 60 * hour)
            val visit = session()
            visit.visit(.1f)
            if (dismiss) visit.dismiss() else repeat(160) { visit.advance(.1f, false, 80) }
            visit.visit(.1f)
            assertNull(visit.advance(.1f, true, 80))
        }
    }

    @Test fun pastCareSurvivesRoomReopeningAndTheRitualWinsOverLifetimeCounts(): Unit = runBlocking {
        val name = "memory-${System.nanoTime()}.db"
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val first = open()
            try {
                val dao = first.companionDao()
                dao.saveHome(CompanionHomeEntity("ginger", touchCount = 50))
                for (days in 3L downTo 1L) {
                    val time = now - days * 24 * hour
                    CompanionLearning.record(dao, "ginger", CareSceneAction.PLAY, time)
                    CompanionLearning.record(dao, "ginger", CareSceneAction.PLAY, time + 50_000L)
                }
                repeat(105) { dao.remember(CompanionJournalEntity("object$it", "ginger", "object", "ball", now - it)) }
                dao.remember(CompanionJournalEntity("elsewhere", "corgi", "care", "PET", now))
            } finally { first.close() }
            val second = open()
            try {
                val dao = second.companionDao()
                val visit = session(PetType.GINGER)
                visit.history = dao.observeSharedMoments("ginger").first()
                assertEquals(3, visit.history.size)
                assertEquals(SharedMoment(BondMoment.PLAY, 1, 3), visit.recall())
                visit.visit(.1f)
                assertEquals(MemoryCue(Reunion.RITUAL, BondMoment.PLAY), visit.advance(.1f, true, 80))
                val snapshot = PetStatusSnapshot("ginger", 90, 75, 70, 70, 35, PetMood.HAPPY, 1, 0, CareAction.PLAY, 1)
                val initiative = CompanionInitiative(PetType.GINGER, InvitationMemory(), { now }, { 12 })
                val home = requireNotNull(dao.getHome("ginger"))
                assertEquals(BondMoment.PET, CompanionBond.habit(PetType.GINGER, home, 35))
                // Both real hosts advance the greeting independently. An invitation must wait
                // even if its own warmup would have finished while that greeting was visible.
                repeat(210) { initiative.advance(.1f, snapshot, home, true, visit) }
                assertNull(initiative.active)
                repeat(65) { visit.advanceGreeting(.1f, snapshot, true, false) }
                assertFalse(visit.greetingDue)
                repeat(210) { initiative.advance(.1f, snapshot, home, true, visit) }
                assertEquals(Invitation.GAME, initiative.active)
                assertEquals(home, dao.getHome("ginger"))
                assertEquals(3, dao.observeSharedMoments("ginger").first().size)
            } finally { second.close() }
        } finally { context.deleteDatabase(name) }
    }

    @Test fun returnAfterGrowingUpWaitsForEnergyWithoutLosingTheFirstGreeting() {
        val growth = PetGrowthStore(context)
        for (pet in PetType.entries) {
            assertTrue(growth.beginBaby(pet, now - 8 * 24 * hour))
            assertTrue(growth.completeEvolution(pet, now, ChildhoodActivity.PLAY))
            val host = session(pet)
            val other = session(pet)
            if (InstinctClock.supportsContinuity(pet)) {
                assertNull(host.claimInstinctRecall(PetStage.BABY, 90))
                assertNull(host.claimInstinctRecall(PetStage.ADULT, 59))
                assertEquals(CompanionEmotion.EXCITED, host.claimInstinctRecall(PetStage.ADULT, 75)?.emotion)
                assertNull(other.claimInstinctRecall(PetStage.ADULT, 75))
            } else {
                val status = PetStatusSnapshot(pet.name.lowercase(), 91, 48, 80, 90, 35,
                    PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                host.visit(.1f)
                assertNull(host.advanceGreeting(.1f, status, true, false))
                val rested = status.copy(energy = 80)
                assertEquals(Reunion.CHILDHOOD, host.advanceGreeting(.1f, rested, true, false)?.reunion)
                other.visit(.1f)
                assertNull(other.advanceGreeting(.1f, rested, true, false))
            }
        }
    }

    @Test fun recentCareTakesPriorityAndTheNextDayReopensOnlyOneRecall() {
        for (pet in PetType.entries.filter(InstinctClock::supportsContinuity)) {
            val rows = (1..4).map { CompanionJournalEntity("$pet-$it", pet.name.lowercase(), "care", "PET", now - it * 24 * hour) }
            val first = session(pet).apply { history = rows }
            val second = session(pet).apply { history = rows }
            val surface = CareSceneOrigin.ROOM
            val store = context.getSharedPreferences("pixelpals_companion", android.content.Context.MODE_PRIVATE)
            val emotions = CompanionEmotions(store, pet) { now }
            emotions.explored(surface)
            assertNull(first.claimInstinctRecall(PetStage.ADULT, 80))
            now += 60_000
            assertEquals(CompanionEmotion.CURIOUS, emotions.claim(CareSceneOrigin.OVERLAY, true)?.emotion)
            assertEquals(CompanionEmotion.CLOSE, second.claimInstinctRecall(PetStage.ADULT, 80)?.emotion)
            assertNull(first.claimInstinctRecall(PetStage.ADULT, 80))
            now += 24 * hour
            assertNotNull(first.claimInstinctRecall(PetStage.ADULT, 80))
            assertNull(second.claimInstinctRecall(PetStage.ADULT, 80))
            now += 8 * 24 * hour
            assertNull(second.claimInstinctRecall(PetStage.ADULT, 80))
        }
    }

    @Test fun memoriesKeepBothNamesAndUseLocalLanguageWithoutRawDetails() {
        for (language in listOf("es", "en")) {
            val local = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(language))
            })
            for (pet in PetType.entries) {
                for (action in listOf(BondMoment.FEED, BondMoment.PET, BondMoment.PLAY)) {
                    val recent = CompanionGreetings.remembered(local, pet, "Sol", "Ana", SharedMoment(action, 1))
                    assertTrue(recent.contains("Sol") && recent.contains("Ana"))
                    assertTrue(recent.contains(if (language == "es") "ayer" else "yesterday"))
                    val older = CompanionGreetings.remembered(local, pet, "Sol", "", SharedMoment(action, 12))
                    assertTrue(older.contains("12"))
                    val routine = CompanionGreetings.remembered(local, pet, "Sol", "", SharedMoment(action, 1, 3))
                    assertNotEquals(recent, routine)
                    assertFalse(routine.contains("%"))
                }
            }
        }
    }
}
