package com.pixelpals.app.feature.home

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
        val request = CareSceneRequest("id-$day", "owner", pet, action, origin, CareSceneMode.MANUAL)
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

    @Test fun explicitActionsCombineAcrossHostsAndRecreationButDoNotLeakBetweenPets(): Unit {
        for (day in 4 downTo 1) {
            encounter(PetType.CORGI, CareSceneAction.PLAY, time(day, 9), day, cancelled = true)
            encounter(PetType.MOKI, CareSceneAction.PLAY, time(day, 9), day)
        }
        assertNull(prefs.habits(PetType.MOKI).current(now))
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
                } finally { local.clearPreferences() }
            }
        }
    }
}
