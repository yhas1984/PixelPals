package com.pixelpals.app.feature.home

import android.content.Context
import android.os.Process
import com.pixelpals.app.core.motion.InstinctChapter
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompanionEmotionsTest {
    private val target = InstrumentationRegistry.getInstrumentation().targetContext
    private val context = IsolatedHomeContext(target)
    private val store = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val pets = listOf(PetType.CORGI, PetType.GINGER, PetType.LUMI)
    private val flyers = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
    private val fourth = listOf(PetType.YUKI, PetType.MENTA, PetType.TELA)
    private val second = listOf(PetType.MOKI, PetType.TARO, PetType.PATITO)
    private val room = CareSceneOrigin.ROOM
    private val desktop = CareSceneOrigin.OVERLAY
    private var now = 1_800_000_000_000L
    private fun responses(pet: PetType) = CompanionResponses(store, pet) { now }

    @After fun cleanup() = context.clearPreferences()

    @Test fun changingPetAndGrowingUpKeepsEachEventIsolated() {
        val growth = PetGrowthStore(context)
        val actions = listOf(CareSceneAction.PLAY, CareSceneAction.PET, CareSceneAction.FEED)
        for ((i, pet) in pets.withIndex()) {
            assertTrue(growth.beginBaby(pet, now - 86_400_000L))
            responses(pet).remember(room, actions[i], true)
        }
        assertNull(responses(PetType.MOKI).emotions.snapshot(now))
        now += 60_000L
        for ((i, pet) in pets.withIndex()) {
            assertTrue(growth.completeEvolution(pet, now))
            assertEquals(PetStage.ADULT, growth.stageOf(pet))
            val fresh = responses(pet).emotions
            assertNull(fresh.claim(room, true))
            assertEquals(CompanionEmotion.after(actions[i]), fresh.claim(desktop, true)?.emotion)
            assertNull(responses(pet).emotions.claim(room, true))
            assertEquals(2 - i, CompanionPreferences(context).pendingEmotions(now).size)
        }
    }

    @Test fun noRewardOrGestureIsReplayedOnADuplicateCallback() {
        for (pet in pets) {
            val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
                PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
            val request = CareSceneRequest("request-$pet", "test", pet, CareSceneAction.PLAY, room,
                CareSceneMode.MANUAL, true)
            val events = responses(pet)
            events.completed(request, CareSceneResult.Cancelled)
            events.completed(request, CareSceneResult.Unavailable)
            events.completed(request, CareSceneResult.Error)
            assertNull(events.emotions.snapshot(now))
            val completed = CareSceneResult.Completed(status, status)
            events.completed(request, completed)
            val actor = requireNotNull(ContextReactions.create(pet, PetStage.ADULT))
            assertNotNull(events.advance(room, true, actor))
            actor.leave()
            now += 60_000L
            assertNull(events.emotions.claim(desktop, false))
            assertNotNull(events.emotions.claim(desktop, true))
            responses(pet).completed(request, completed)
            assertNull(responses(pet).advance(room, true, actor))
            assertNull(events.emotions.snapshot(now))
            assertNull(events.preferred)
        }
    }

    @Test fun timeTravelAndExpirationCannotReviveAnOldDecision() {
        val events = responses(PetType.GINGER)
        events.emotions.explored(desktop)
        now += 30_000L
        assertNull(events.emotions.claim(room, true))
        now -= 10_000L
        assertNull(events.emotions.snapshot(now))
        now += 60_000L
        assertNull(events.emotions.claim(room, true))
        events.emotions.explored(desktop)
        now += 900_000L
        assertNull(events.emotions.claim(room, true))
        now -= 240_000L
        assertNull(events.emotions.claim(room, true))
        events.emotions.explored(desktop)
        now += 180_000L
        assertEquals(CompanionEmotion.CURIOUS, events.emotions.claim(room, true)?.emotion)
        assertNull(events.preferred)
    }

    @Test fun latestConfirmedActivityReplacesThePreviousOneWithoutExtendingIt() {
        val events = responses(PetType.LUMI)
        events.remember(room, CareSceneAction.PLAY, true)
        now += 30_000L
        events.remember(desktop, CareSceneAction.REST, false)
        val start = now
        now += 450_000L
        val pending = requireNotNull(events.emotions.snapshot(now))
        assertEquals(start, pending.startedAt)
        assertEquals(CompanionEmotion.SERENE, pending.emotion)
        assertEquals(.6f, events.emotions.claim(room, true)!!.strength, .001f)
        assertNull(events.emotions.claim(desktop, true))
    }

    @Test fun instinctsRetainOnlyConfirmedCareThroughGrowthAndRestoreItOnce() {
        val group = second + flyers + fourth
        val growth = PetGrowthStore(context)
        val prefs = CompanionPreferences(context)
        val actions = listOf(CareSceneAction.PLAY, CareSceneAction.PET, CareSceneAction.CLEAN)
        now = System.currentTimeMillis() - 300_000L
        val requests = group.mapIndexed { i, pet ->
            assertTrue(growth.beginBaby(pet, now - 86_400_000L))
            val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
                PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
            val request = CareSceneRequest("request-$pet", "test", pet, actions[i % actions.size], room, CareSceneMode.MANUAL, true)
            val completed = CareSceneResult.Completed(status, status)
            val events = responses(pet)
            events.completed(request, CareSceneResult.Cancelled)
            events.completed(request, CareSceneResult.Unavailable)
            events.completed(request, CareSceneResult.Error)
            events.completed(request.copy(action = CareSceneAction.MEDICINE), completed)
            assertNull(events.emotions.snapshot(now))
            events.completed(request, completed)
            assertFalse(events.hasPending(desktop))
            assertFalse(store.contains(CompanionResponses.encounterKey(pet)))
            request to completed
        }
        val exportedAt = now + 60_000L
        val pending = prefs.pendingEmotions(exportedAt)
        assertEquals(group.toSet(), pending.map { it.pet }.toSet())
        prefs.restoreEmotions(emptyList(), exportedAt)
        assertTrue(prefs.pendingEmotions(exportedAt).isEmpty())
        prefs.restoreEmotions(pending, exportedAt)
        now = System.currentTimeMillis()
        for ((i, pet) in group.withIndex()) {
            assertTrue(growth.completeEvolution(pet, now))
            assertEquals(PetStage.ADULT, growth.stageOf(pet))
            assertEquals(CompanionEmotion.after(actions[i % actions.size]), responses(pet).emotions.claim(desktop, true)?.emotion)
            val (request, completed) = requests[i]
            responses(pet).completed(request, completed)
            assertNull(responses(pet).emotions.snapshot(now))
        }
        prefs.restoreEmotions(pending, exportedAt)
        assertTrue(prefs.pendingEmotions(System.currentTimeMillis()).isEmpty())
    }

    /** Run with -e emotionPhase write/read/verify in three separate instrumentation processes. */
    @Test fun processHandoff() {
        val phase = InstrumentationRegistry.getArguments().getString("emotionPhase")
        val name = "test_emotion_process_handoff"
        val file = target.getSharedPreferences(name, Context.MODE_PRIVATE)
        val pid = Process.myPid()
        val timestamp = System.currentTimeMillis()
        if (phase == null || phase == "write") {
            assertTrue(file.edit().clear().commit())
            for (pet in second + flyers + fourth) {
                val story = InstinctStory(file, pet)
                assertEquals(InstinctChapter.DISCOVERY, story.begin(false))
                story.finish()
            }
            for (pet in pets + second + flyers + fourth) CompanionResponses(file, pet) { timestamp - 360_000L }
                .remember(room, CareSceneAction.PLAY, true)
            assertTrue(file.edit().putInt("writer", pid).commit())
        }
        if (phase == null || phase == "read") {
            if (phase != null) assertNotEquals(pid, file.getInt("writer", pid))
            for (pet in second + flyers + fourth) {
                val story = InstinctStory(file, pet)
                assertEquals(InstinctChapter.PRACTICE, story.begin(false))
                story.finish()
            }
            for (pet in pets + second + flyers + fourth) {
                val effect = CompanionEmotions(file, pet).claim(desktop, true)
                assertEquals(CompanionEmotion.EXCITED, effect?.emotion)
                assertTrue(requireNotNull(effect).strength in .6f.. .81f)
            }
            assertTrue(file.edit().putInt("reader", pid).commit())
        }
        if (phase == null || phase == "verify") {
            if (phase != null) assertNotEquals(pid, file.getInt("reader", pid))
            for (pet in second + flyers + fourth) assertEquals(InstinctChapter.CONFIDENCE, InstinctStory(file, pet).begin(false))
            for (pet in pets + second + flyers + fourth) assertNull(CompanionEmotions(file, pet).claim(room, true))
            target.deleteSharedPreferences(name)
        }
    }
}
