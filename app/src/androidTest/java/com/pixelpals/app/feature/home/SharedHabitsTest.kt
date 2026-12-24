package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.InstinctChapter
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.PetView
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedHabitsTest {
    private val context = IsolatedHomeContext(InstrumentationRegistry.getInstrumentation().targetContext)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val prefs = CompanionPreferences(context)
    private val date: LocalDate = LocalDate.now()
    private fun time(ago: Int, hour: Int): Long = date.minusDays(ago.toLong()).atTime(hour, 10)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var now: Long = time(0, 9)
    private fun status(pet: PetType): PetStatusSnapshot = PetStatusSnapshot(pet.name.lowercase(),
        91, 75, 74, 80, 35, PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)

    @After fun cleanup(): Unit = context.clearPreferences()

    private fun encounter(pet: PetType, action: CareSceneAction, at: Long, day: Int,
                          target: Context = context, cancelled: Boolean = false): Unit {
        val store = target.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
        val responses = CompanionResponses(store, pet) { at }
        val origin = if (day % 2 == 0) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY
        // The app allocates one request ID per encounter, even on the same calendar day.
        val request = CareSceneRequest("id-$day-$at-$action", "owner", pet, action, origin, CareSceneMode.MANUAL)
        responses.completed(request, if (cancelled) CareSceneResult.Cancelled
            else CareSceneResult.Completed(status(pet), status(pet)))
    }

    private fun learn(pet: PetType, action: CareSceneAction, hour: Int, target: Context = context): Unit {
        for (day in 3 downTo 1) encounter(pet, action, time(day, hour), day, target)
    }

    private fun offer(pet: PetType, energy: Int = 75): CompanionInitiative {
        val visit = CompanionMemory(pet, CompanionPreferences(context)) { now }
        val controller = CompanionInitiative(pet, InvitationMemory(), { 0L }, { 12 })
        val snapshot = status(pet).copy(energy = energy)
        repeat(210) { controller.advance(.1f, snapshot, null, true, visit) }
        return controller
    }

    @Test fun weekOfAlternatingHostsCountsOnlyCompletedRituals(): Unit {
        for ((pet, hour, action) in listOf(Triple(PetType.CORGI, 17, CareSceneAction.PLAY),
            Triple(PetType.GINGER, 13, CareSceneAction.PET), Triple(PetType.LUMI, 22, CareSceneAction.REST))) {
            val habits = prefs.habits(pet)
            for (day in 1..3) encounter(pet, action, time(7 - day, hour), day)
            var lastAnswer = 0L
            var completedDays = 3
            for (day in 4..7) {
                now = time(7 - day, hour) + day * 60_000L
                val first = if (day % 2 == 0) CareSceneOrigin.ROOM else CareSceneOrigin.OVERLAY
                val second = if (first == CareSceneOrigin.ROOM) CareSceneOrigin.OVERLAY else CareSceneOrigin.ROOM
                fun reopen(origin: CareSceneOrigin): CompanionInitiative {
                    val visit = CompanionMemory(pet, CompanionPreferences(context)) { now }
                    return CompanionInitiative(pet, InvitationMemory(), { now }, { hour }).apply {
                        repeat(205) { advance(.1f, status(pet), null, true, visit, origin, true) }
                    }
                }
                val label = "$pet day $day $first"
                val expected = requireNotNull(habits.description(now, prefs.restSchedule)) { label }
                assertEquals(label, expected, reopen(first).ritual)
                now += 5_000L
                assertNull(label, reopen(second).ritual)
                // Accept across surfaces, ignore, cancel, then accept across surfaces again.
                if (day != 5) encounter(pet, action, now, day + 1, cancelled = day == 6)
                if (day == 4 || day == 7) {
                    lastAnswer = now
                    completedDays++
                }
                assertEquals(label, lastAnswer, habits.lastResponse())
                assertEquals(label, completedDays, habits.current(now)?.days)
            }
        }
    }

    @Test fun flyingAndStationaryPetsRememberAcceptedPlayAcrossAWeekAndForgetAnAbandonedHour(): Unit {
        val rest = prefs.restSchedule.copy(enabled = false)
        for ((pet, expected) in listOf(PetType.BLOOP to CompanionRitual.HEART_BUBBLE,
            PetType.ANGEL to CompanionRitual.STAR_ARCH, PetType.DIABLILLO to CompanionRitual.FIREWORK, PetType.YUKI to CompanionRitual.SNOW_FRIEND,
            PetType.MENTA to CompanionRitual.MINT_BLOOM, PetType.TELA to CompanionRitual.SILK_STAR)) {
            for (day in 1..3) encounter(pet, CareSceneAction.PLAY, time(7 - day, 12), day)
            var lastAnswer = 0L
            var playedDays = 3
            for (day in 4..7) {
                val at = time(7 - day, 12)
                val label = "$pet day $day"
                val habits = prefs.habits(pet)
                assertEquals(label, expected, habits.startInstinct(at, rest, 75) { true })
                // Respond twice during the week. Ignore day five, cancel on day six.
                if (day != 5) encounter(pet, CareSceneAction.PLAY, at + 5000L, day, cancelled = day == 6)
                if (day == 4 || day == 7) {
                    lastAnswer = at + 5000L
                    playedDays++
                }
                val reopened = CompanionPreferences(context).habits(pet)
                assertNull(label, reopened.startInstinct(at + 6000L, rest, 75) { error(label) })
                assertEquals(label, lastAnswer, reopened.lastResponse())
                assertEquals(label, playedDays, reopened.current(at + 6000L)?.days)
            }
            assertNull(prefs.habits(pet).startInstinct(time(-7, 12), rest, 75) { error("Stale hour") })
        }
    }

    @Test fun anAnsweredRitualSurvivesAChangeOfStageWithoutSkippingDiscovery() {
        for (pet in PetType.entries.filterNot { it in pets }) {
            now = time(0, 14)
            learn(pet, CareSceneAction.PLAY, 14)
            val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
            val habits = prefs.habits(pet)
            assertNotNull(habits.startInstinct(now, prefs.restSchedule, 90) { true })
            encounter(pet, CareSceneAction.PLAY, now + 5_000L, 0, cancelled = true)
            assertFalse(habits.recentlyPlayedTogether(now + 6_000L))
            encounter(pet, CareSceneAction.PLAY, now + 10_000L, 0)
            now += 45 * 60_000L
            val baby = InstinctStory(store, pet) { now }
            assertEquals(InstinctChapter.DISCOVERY, baby.begin(false))
            assertNull(baby.finish())
            val adult = InstinctStory(store, pet) { now }
            assertEquals(InstinctChapter.SHARED_PRACTICE, adult.begin(false))
            adult.cancel()
            assertEquals(InstinctChapter.SHARED_PRACTICE, baby.begin(false))
            assertEquals(CompanionEmotion.CLOSE, baby.finish()?.emotion)
            assertEquals(InstinctChapter.CONFIDENCE, adult.begin(false))
            assertFalse(habits.recentlyPlayedTogether(now + 46 * 60_000L))
        }
    }

    @Test fun exclusiveRitualsUseOneLocalDateAcrossHostsAndOnlyRealAnswersTeach(): Unit {
        for ((pet, hour, action) in listOf(Triple(PetType.CORGI, 17, CareSceneAction.PLAY),
            Triple(PetType.GINGER, 13, CareSceneAction.PET), Triple(PetType.LUMI, 22, CareSceneAction.REST))) {
            learn(pet, action, hour)
            now = time(0, hour)
            val habits = prefs.habits(pet)
            val expected = when (pet) {
                PetType.CORGI -> CompanionRitual.BALL
                PetType.GINGER -> CompanionRitual.CORNER
                else -> CompanionRitual.GOODNIGHT
            }
            assertEquals(expected, habits.description(now, prefs.restSchedule))
            val history = InvitationMemory()
            val visit = CompanionMemory(pet, prefs) { now }
            fun start(origin: CareSceneOrigin, session: InvitationMemory): CompanionInitiative {
                val controller = CompanionInitiative(pet, session, { now }, { hour })
                repeat(205) { controller.advance(.1f, status(pet), null, true, visit, origin, true) }
                return controller
            }
            val room = start(CareSceneOrigin.ROOM, history)
            assertEquals(expected, room.ritual)
            assertEquals(3, habits.current(now)?.days)
            assertEquals(0L, habits.lastResponse())
            if (pet == PetType.CORGI) {
                assertNull(room.gamePose(PetStage.BABY, LearnedPersonality.initial, true))
                now += 700L
                assertEquals(ContextPose.INVITE, room.gamePose(PetStage.BABY, LearnedPersonality.initial, true))
                room.handOff()
                room.reset()
                val desktop = start(CareSceneOrigin.OVERLAY, history)
                assertTrue(desktop.resumedStory)
                assertNull(desktop.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
                desktop.reset()
            }
            if (pet == PetType.GINGER) {
                room.beginCornerVisit(true)
                now += 450
                assertEquals(ContextPose.WATCH, room.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
                now += 1500
                assertEquals(ContextPose.BLINK, room.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
                assertNull(room.toyProgress)
            }
            if (pet == PetType.LUMI) {
                assertNull(room.active)
                now += 1200
                assertEquals(.5f, requireNotNull(room.farewell), .01f)
                now += 1200
                room.advance(.1f, status(pet), null, true, visit)
                assertFalse(room.presenting)
            }
            assertFalse(start(CareSceneOrigin.OVERLAY, InvitationMemory()).presenting)
            encounter(pet, action, now, 0, cancelled = true)
            assertEquals(0L, habits.lastResponse())
            encounter(pet, action, now, 0)
            assertEquals(now, habits.lastResponse())
            assertEquals(4, habits.current(now)?.days)
            now = time(-1, hour)
            assertEquals(expected, start(CareSceneOrigin.OVERLAY, InvitationMemory()).ritual)
            now = time(-9, hour)
            assertNull(habits.description(now, prefs.restSchedule))
            assertNull(start(CareSceneOrigin.ROOM, InvitationMemory()).ritual)
        }
    }

    @Test fun aSecondTimeSlotAndClockRollbackCannotRepeatTodaysRitual() {
        val pet = PetType.GINGER
        learn(pet, CareSceneAction.PET, 10)
        learn(pet, CareSceneAction.PET, 16)
        now = time(0, 10)
        assertEquals(CompanionRitual.CORNER, offer(pet).ritual)
        now = time(0, 16)
        assertNull(offer(pet).ritual)
        now = time(1, 16)
        assertNull(offer(pet).ritual)
        now = time(-1, 16)
        assertEquals(CompanionRitual.CORNER, offer(pet).ritual)
    }

    @Test fun localSlotsFollowTheZoneAcrossDstWithoutDuplicatingTheDate() {
        val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
        var zone = ZoneId.of("Europe/Madrid")
        val habits = SharedHabits(store, PetType.CORGI) { zone }
        fun at(day: Int, hour: Int): Long = LocalDate.of(2026, 3, 29).plusDays(day.toLong())
            .atTime(hour, 5).atZone(zone).toInstant().toEpochMilli()
        for (day in -3..-1) {
            val edit = store.edit()
            habits.record(CareSceneAction.PLAY, at(day, 17), edit)
            edit.apply()
        }
        val instant = at(0, 17)
        val habit = requireNotNull(habits.current(instant))
        assertFalse(habits.present(habit, instant) { false })
        assertTrue(habits.present(habit, instant) { true })
        zone = ZoneId.of("America/New_York")
        assertNull(habits.current(instant))
        assertFalse(habits.present(requireNotNull(habits.current(at(0, 17))), at(0, 17)) { true })
        assertTrue(habits.present(requireNotNull(habits.current(at(1, 17))), at(1, 17)) { true })
    }

    @Test fun greetingNeedAndAnniversaryDoNotConsumeTheBallRitual() {
        val pet = PetType.CORGI
        now = time(0, 17)
        learn(pet, CareSceneAction.PLAY, 17)
        prefs.markSeen(pet, time(3, 17))
        val visit = CompanionMemory(pet, prefs) { now }
        visit.visit(.1f)
        val session = InvitationMemory()
        val controller = CompanionInitiative(pet, session, { now }, { 17 })
        val home = CompanionHomeEntity("corgi", adoptedAt = time(7, 17))
        repeat(210) { controller.advance(.1f, status(pet), home, true, visit) }
        assertTrue(visit.greetingDue)
        assertFalse(controller.presenting)
        visit.dismiss()
        repeat(210) { controller.advance(.1f, status(pet).copy(hunger = 20), home, true, visit) }
        assertNull(visit.active)
        repeat(210) { controller.advance(.1f, status(pet), home, true, visit) }
        assertEquals(SpecialKind.ANNIVERSARY, visit.active?.special?.kind)
        assertFalse(controller.presenting)
        visit.dismiss()
        repeat(210) { controller.advance(.1f, status(pet), home, true, visit) }
        assertFalse(controller.presenting)
        now += 160_000L
        repeat(210) { controller.advance(.1f, status(pet), home, true, visit) }
        assertEquals(CompanionRitual.BALL, controller.ritual)
        assertNull(controller.story)
        assertEquals(ContextPose.INVITE, controller.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
        assertNull(controller.gamePose(PetStage.ADULT, LearnedPersonality.initial, true))
    }

    @Test fun gingerObservesNewSpotsAndKeepsTheTwoSurfacesIndependent() {
        prefs.confirmGingerCorner(false, .23f)
        prefs.confirmGingerCorner(true, .41f)
        prefs.confirmGingerCorner(false, .75f)
        assertEquals(RitualCorner(.75f, true), prefs.gingerCorner(false))
        assertEquals(RitualCorner(.41f), prefs.gingerCorner(true))
        prefs.confirmGingerCorner(false, .78f)
        assertEquals(RitualCorner(.78f), CompanionPreferences(context).gingerCorner(false))
    }

    @Test fun explicitActionsCombineAcrossHostsAndRecreationButDoNotLeakBetweenPets(): Unit {
        for (day in 4 downTo 1) {
            encounter(PetType.CORGI, CareSceneAction.PLAY, time(day, 9), day, cancelled = true)
            encounter(PetType.MOKI, CareSceneAction.PLAY, time(day, 9), day)
        }
        assertEquals(4, prefs.habits(PetType.MOKI).current(now)?.days)
        assertNull(prefs.habits(PetType.BLOOP).current(now))
        assertNull(prefs.habits(PetType.CORGI).current(now))
        repeat(10) { encounter(PetType.CORGI, CareSceneAction.PLAY, time(3, 9), it) }
        assertNull(prefs.habits(PetType.CORGI).current(now))
        learn(PetType.CORGI, CareSceneAction.PLAY, 9)
        assertNull(prefs.habits(PetType.GINGER).current(now))
        assertEquals(3, CompanionPreferences(context).habits(PetType.CORGI).current(now)?.days)
        assertNull(prefs.habits(PetType.CORGI).current(time(0, 15)))
    }

    @Test fun oneInvitationAcrossBothHostsEvenAfterRecreationAndNoneForFinishedOrQuietActivities(): Unit {
        for (pet in pets) {
            for (day in 3 downTo 1) {
                encounter(pet, CareSceneAction.FEED, time(day, 7), day)
                encounter(pet, CareSceneAction.PLAY, time(day, 9), day)
                encounter(pet, CareSceneAction.PET, time(day, 13), day)
                encounter(pet, CareSceneAction.PLAY, time(day, 17), day)
                encounter(pet, CareSceneAction.REST, time(day, 20), day)
            }
            now = time(0, 7)
            assertNull(offer(pet).active)
            now = time(0, 9)
            assertNull(offer(pet, 45).active)
            val first = offer(pet)
            assertTrue(first.isSharedRoutine)
            assertEquals(Invitation.GAME, first.active)
            assertNull(offer(pet).active)
            now = time(0, 13)
            assertEquals(Invitation.CUDDLE, offer(pet).active)
            now = time(0, 17)
            encounter(pet, CareSceneAction.PLAY, now, 0)
            assertNull(offer(pet).active)
            now = time(0, 20)
            assertNull(offer(pet).active)
            val habit: SharedHabit = requireNotNull(prefs.habits(pet).current(now))
            val greeting: String = CompanionGreetings.habitual(context, pet, "Sol", "Ana", habit)
            assertTrue(greeting.contains("Sol") && greeting.contains("Ana"))
        }
    }

    @Test fun actualHostsChooseTheSameActivityFromMixedHistoryWithoutWritingNewEvidence(): Unit = runBlocking {
        withContext(Dispatchers.Main) {
            val hour: Int = java.time.LocalTime.now().hour
            for (pet in pets) for (stage in PetStage.entries) {
                learn(pet, CareSceneAction.PET, hour)
                val scene = HomeSceneView(context)
                val overlay = PetView(context, 1080, 2400, 288, pet)
                try {
                    scene.onInvitation = {}
                    scene.loadPet(pet, stage)
                    scene.setMemoryHistory(pet, emptyList())
                    overlay.setCompanionHome(CompanionHomeEntity(pet.name.lowercase()), emptyList())
                    for (daily in listOf(requireNotNull(scene.routine), requireNotNull(overlay.routine))) {
                        assertEquals(CareSceneAction.PET, daily.sharedHabit()?.action)
                        repeat(150) { daily.advance(.1f, true, 80, LearnedPersonality.initial) }
                        assertEquals(RoutineStep.WALK, daily.next(.5f, .2f))
                        assertEquals(RoutineStep.CONNECT, daily.next(.2f, .2f))
                    }
                    assertEquals(3, prefs.habits(pet).highlights(System.currentTimeMillis()).single().days)
                } finally {
                    scene.releasePet()
                    overlay.pauseAnimation()
                }
            }
        }
    }

    @Test fun learnedOutingsRespectTheLastCareAndOneLocalDayEvenAcrossTwoPlayTimes() {
        val rest = prefs.restSchedule
        for ((pet, ritual) in listOf(PetType.MOKI to CompanionRitual.LOOKOUT,
            PetType.TARO to CompanionRitual.PINWHEEL, PetType.PATITO to CompanionRitual.ROUND_TRIP,
            PetType.BLOOP to CompanionRitual.HEART_BUBBLE, PetType.ANGEL to CompanionRitual.STAR_ARCH,
            PetType.DIABLILLO to CompanionRitual.FIREWORK, PetType.YUKI to CompanionRitual.SNOW_FRIEND,
            PetType.MENTA to CompanionRitual.MINT_BLOOM, PetType.TELA to CompanionRitual.SILK_STAR)) {
            val habits = prefs.habits(pet)
            for (day in 3 downTo 1) {
                encounter(pet, CareSceneAction.PLAY, time(day, 9), day, cancelled = true)
                encounter(pet, CareSceneAction.PET, time(day, 9), day)
            }
            assertNull(habits.current(now))
            repeat(8) { encounter(pet, CareSceneAction.PLAY, time(3, 9), it) }
            assertNull(habits.current(now))
            learn(pet, CareSceneAction.PLAY, 9)
            learn(pet, CareSceneAction.PLAY, 17)
            assertEquals(3, habits.current(now)?.days)
            assertEquals(ritual, habits.description(now, rest))
            encounter(pet, CareSceneAction.FEED, now - 80 * 60_000L, 0)
            assertNull(habits.startInstinct(now, rest, 75) { error("Recent encounter") })
            val start = now + 10 * 60_000L
            val minimum = if (pet in listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO,
                PetType.YUKI, PetType.MENTA, PetType.TELA)) 60 else 50
            assertNull(habits.startInstinct(start, rest, minimum - 1) { error("Too tired") })
            assertNull(habits.startInstinct(start, rest.copy(enabled = true, endMinute = 660), 75) { error("Rest") })
            assertNull(habits.startInstinct(start, rest, 75) { false })
            assertEquals(ritual, habits.startInstinct(start, rest, minimum) { true })
            assertEquals(0L, habits.lastResponse())
            encounter(pet, CareSceneAction.PLAY, start + 5_000, 0, cancelled = true)
            assertEquals(0L, habits.lastResponse())
            encounter(pet, CareSceneAction.PLAY, start + 6_000, 0)
            encounter(pet, CareSceneAction.PLAY, start + 7_000, 0)
            val reopened = CompanionPreferences(context).habits(pet)
            assertEquals(start + 6_000, reopened.lastResponse())
            assertNull(reopened.startInstinct(time(0, 17), rest, 75) { error("Second presentation") })
            assertEquals(ritual, reopened.startInstinct(time(-1, 9), rest, 75) { true })
        }
        prefs.restoreEmotions(emptyList(), now)
        for (pet in listOf(PetType.MOKI, PetType.TARO, PetType.PATITO, PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO,
                PetType.YUKI, PetType.MENTA, PetType.TELA)) {
            assertNull(prefs.habits(pet).current(now))
            assertEquals(0L, prefs.habits(pet).lastResponse())
        }
    }

    @Test fun routinesOnlyPanelExplainsTheActualGestureInBothLanguages() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (language in listOf("es", "en")) {
                val config = Configuration(context.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(language))
                }
                val local = IsolatedHomeContext(context.createConfigurationContext(config))
                try {
                    val panel = PersonalityView(local)
                    val toggle = (panel.getChildAt(0) as ViewGroup).getChildAt(0) as Button
                    val text = panel.getChildAt(3) as TextView
                    for ((pet, detail) in listOf(PetType.MOKI to R.string.ritual_detail_lookout,
                        PetType.TARO to R.string.ritual_detail_pinwheel, PetType.PATITO to R.string.ritual_detail_round_trip,
                        PetType.BLOOP to R.string.ritual_detail_heart_bubble, PetType.ANGEL to R.string.ritual_detail_star_arch,
                        PetType.DIABLILLO to R.string.ritual_detail_firework,
                        PetType.YUKI to R.string.ritual_detail_snow_friend, PetType.MENTA to R.string.ritual_detail_mint_bloom,
                        PetType.TELA to R.string.ritual_detail_silk_star)) {
                        panel.render(pet, LearnedPersonality.initial)
                        assertEquals(View.VISIBLE, panel.visibility)
                        assertEquals(View.GONE, text.visibility)
                        assertEquals(local.getString(R.string.habit_title), toggle.text.toString())
                        toggle.performClick()
                        assertEquals(local.getString(R.string.habit_play_learning, 3), text.text.toString())
                        learn(pet, CareSceneAction.PLAY, 12, local)
                        panel.render(pet, LearnedPersonality.initial)
                        assertEquals(View.GONE, panel.getChildAt(1).visibility)
                        assertEquals(View.GONE, panel.getChildAt(2).visibility)
                        assertTrue(text.text.contains(local.getString(detail)))
                        assertTrue(text.text.contains(local.getString(R.string.habit_play)))
                        assertTrue(text.text.contains(if (language == "es") "3 días" else "3 days"))
                        if (pet in listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO,
                            PetType.YUKI, PetType.MENTA, PetType.TELA)) {
                            val width = (320 * local.resources.displayMetrics.density).toInt()
                            panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                            panel.layout(0, 0, width, panel.measuredHeight)
                            assertTrue(text.lineCount > 0 && text.layout.getEllipsisCount(text.lineCount - 1) == 0)
                            val image = Bitmap.createBitmap(width, panel.height, Bitmap.Config.ARGB_8888)
                            try {
                                panel.draw(Canvas(image))
                                File(local.cacheDir, "routine-$language-${pet.name.lowercase()}.png").outputStream().use {
                                    check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                                }
                            } finally { image.recycle() }
                        }
                        toggle.performClick()
                        assertEquals(View.GONE, text.visibility)
                    }
                    panel.render(PetType.CORGI, LearnedPersonality.initial)
                    assertEquals(View.VISIBLE, panel.visibility)
                    assertEquals(View.GONE, text.visibility)
                    assertNotEquals(local.getString(R.string.habit_title), toggle.text.toString())
                } finally { local.clearPreferences() }
            }
        }
    }

    @Test fun expandedPersonalityShowsLocalizedTimesAndCollapsesForTheNextPet(): Unit {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (language in listOf("es", "en")) {
                val configuration = Configuration(context.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(language))
                }
                val local = IsolatedHomeContext(context.createConfigurationContext(configuration))
                try {
                    val panel = PersonalityView(local)
                    val toggle = (panel.getChildAt(0) as ViewGroup).getChildAt(0) as Button
                    val text = panel.getChildAt(3) as TextView
                    val pet = PetType.GINGER
                    for (day in 3 downTo 1) {
                        encounter(pet, CareSceneAction.PET, time(day, 8), day, local)
                        encounter(pet, CareSceneAction.PLAY, time(day, 17), day, local)
                        encounter(pet, CareSceneAction.REST, time(day, 21), day, local)
                    }
                    panel.render(pet, LearnedPersonality(Temperament.VERSATILE, 3, .5f, .5f, 0f))
                    toggle.performClick()
                    assertEquals(View.VISIBLE, text.visibility)
                    assertTrue(text.text.toString(), text.text.contains(local.getString(R.string.habit_yarn)))
                    assertTrue(text.text.contains(local.getString(R.string.habit_rest)))
                    assertTrue(text.text.contains(local.getString(R.string.ritual_detail_corner)))
                    assertTrue(text.text.contains(if (language == "es") "3 días" else "3 days"))
                    val width = (local.resources.displayMetrics.density * 328).toInt()
                    panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                    panel.layout(0, 0, width, panel.measuredHeight)
                    assertEquals(text.text.length, text.layout.getLineEnd(text.lineCount - 1))
                    val image = Bitmap.createBitmap(width, panel.height, Bitmap.Config.ARGB_8888)
                    try {
                        panel.draw(Canvas(image))
                        File(context.cacheDir, "habits-$language.png").outputStream().use {
                            check(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                    } finally { image.recycle() }
                    panel.render(PetType.LUMI, LearnedPersonality.initial)
                    assertEquals(View.GONE, text.visibility)
                    toggle.performClick()
                    assertFalse(text.text.contains(local.getString(R.string.habit_yarn)))
                    assertFalse(text.text.contains(local.getString(R.string.ritual_detail_corner)))
                } finally { local.clearPreferences() }
            }
        }
    }
}
