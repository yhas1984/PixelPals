package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneMode
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.SeededPetRandom
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class FlightEmotionTest {
    private val flyers = listOf(PetType.BLOOP, PetType.ANGEL, PetType.DIABLILLO)
    private val room = CareSceneOrigin.ROOM
    private val desktop = CareSceneOrigin.OVERLAY

    // Only the preference operations used by the emotional record and play history. Edits become visible on apply.
    private fun preferences(): SharedPreferences {
        val values = mutableMapOf<String, Any>()
        val api = SharedPreferences::class.java
        val editor = SharedPreferences.Editor::class.java
        return Proxy.newProxyInstance(api.classLoader, arrayOf(api)) { _, method, args ->
            when (method.name) {
                "getString", "getLong", "getStringSet" -> values[args[0]] ?: args[1]
                "edit" -> {
                    val changes = mutableMapOf<String, Any?>()
                    Proxy.newProxyInstance(editor.classLoader, arrayOf(editor)) { proxy, op, params ->
                        when (op.name) {
                            "putString", "putLong", "putStringSet" -> changes[params[0] as String] = params[1]
                            "remove" -> changes[params[0] as String] = null
                            "apply" -> for ((key, value) in changes) {
                                if (value == null) values.remove(key) else values[key] = value
                            }
                            else -> error(op.name)
                        }
                        proxy
                    }
                }
                else -> error(method.name)
            }
        } as SharedPreferences
    }

    @Test fun anInterruptedFlightCannotSkipAChapterOrSpendTheAdultFinale() {
        for (pet in flyers) {
            val store = preferences()
            var now = 2_000_000L
            fun host(stage: PetStage, play: Boolean = false) = HomeInstinct(pet, stage,
                CompanionMotion().apply { finishExcursion(false) },
                requireNotNull(InstinctClock.create(pet, SeededPetRandom(6))),
                claimEmotion = { if (play) EmotionalEffect(CompanionEmotion.EXCITED, .85f) else null },
                story = InstinctStory(store, pet) { now })
            fun start(host: HomeInstinct, energy: Int = 80): InstinctChapter? {
                for (tick in 1..180) {
                    host.advance(.1f, true, emptyList(), 1f, energy)
                    host.flight?.let {
                        assertEquals(it.chapter, host.chapter)
                        return it.chapter
                    }
                }
                error("No flight for $pet")
            }
            fun finish(host: HomeInstinct) {
                repeat(80) { if (host.flight != null) host.advance(.1f, true, emptyList(), 1f) }
                assertNull(host.flight)
                assertNull(host.chapter)
            }
            val gentle = host(PetStage.BABY)
            assertNull(start(gentle, 59))
            assertTrue(requireNotNull(gentle.flight).gentle)
            finish(gentle)
            val interrupted = host(PetStage.BABY)
            assertEquals(InstinctChapter.DISCOVERY, start(interrupted))
            interrupted.advance(.1f, true, emptyList(), 1f, 59)
            assertFalse(interrupted.active)
            val baby = host(PetStage.BABY)
            val other = host(PetStage.ADULT)
            assertEquals(InstinctChapter.DISCOVERY, start(baby))
            assertEquals(InstinctChapter.DISCOVERY, start(other))
            finish(baby)
            now += 60_000L
            val shared = host(PetStage.ADULT, play = true)
            assertEquals(InstinctChapter.SHARED_PRACTICE, start(shared))
            finish(shared)
            assertEquals(CompanionEmotion.CLOSE, shared.expression?.effect?.emotion)
            finish(other)
            assertNull(other.expression)
            val finale = host(PetStage.ADULT)
            assertEquals(InstinctChapter.CONFIDENCE, start(finale))
            finish(finale)
            assertEquals(CompanionEmotion.CLOSE, finale.expression?.effect?.emotion)
            assertNull(start(host(PetStage.ADULT)))
            now += 6 * 3_600_000L
            assertEquals(InstinctChapter.DISCOVERY, start(host(PetStage.ADULT)))
        }
    }

    @Test fun confirmedCareSurvivesRecreationAndOnlyOneHostCanUseIt() {
        for (origin in CareSceneOrigin.entries) for (action in CareSceneAction.entries) {
            val store = preferences()
            val target = if (origin == desktop) room else desktop
            var now = 2_000_000L
            val requests = flyers.map { pet ->
                val request = CareSceneRequest("event-$pet", "test", pet, action, origin, CareSceneMode.MANUAL)
                val status = PetStatusSnapshot(pet.name.lowercase(), 91, 75, 74, 80, 55,
                    PetMood.HAPPY, 1, 10, CareAction.PLAY, 1)
                val result = CareSceneResult.Completed(status, status)
                val host = CompanionResponses(store, pet) { now }
                host.completed(request, CareSceneResult.Cancelled)
                host.completed(request, result.copy(after = status.copy(petId = "other")))
                assertNull(host.emotions.snapshot(now))
                host.completed(request, result)
                assertEquals(CompanionEmotion.after(action), host.emotions.snapshot(now)?.emotion)
                request to result
            }
            now += 44_999L
            for (pet in flyers) assertNull(CompanionEmotions(store, pet) { now }.claim(target, true))
            now++
            for ((request, result) in requests) {
                val fresh = CompanionEmotions(store, request.pet) { now }
                val saved = fresh.snapshot(now)
                assertNull(fresh.claim(origin, true))
                assertEquals(CompanionEmotion.after(action), fresh.claim(target, true)?.emotion)
                CompanionResponses(store, request.pet) { now }.completed(request, result)
                assertNull(fresh.snapshot(now))
                fresh.restore(saved, now)
                assertNull(fresh.snapshot(now))
            }
        }
    }

    @Test fun everyAgeHasDistinctExpressionsWithoutClimbingSleepingOrBreathingFire() {
        fun sequence(pet: PetType, stage: PetStage, mood: CompanionEmotion): List<Int> {
            val pose = InstinctExpression(pet, stage, EmotionalEffect(mood, .8f))
            val frames = mutableListOf<Int>()
            do {
                val frame = pose.frame
                assertTrue(when (pet) {
                    PetType.BLOOP -> frame in 0..5
                    PetType.ANGEL -> frame in 0..1 || frame in 8..10 || frame == 12 ||
                        (if (stage == PetStage.BABY) frame in 2..3 else frame == 15)
                    else -> frame in listOf(0, 1, 7, 9)
                })
                assertEquals(pet == PetType.DIABLILLO && frame in 7..9, pose.facesLeft)
                if (frames.lastOrNull() != frame) frames.add(frame)
            } while (pose.advance(.04f))
            return frames
        }
        for (pet in flyers) {
            val baby = CompanionEmotion.entries.map { sequence(pet, PetStage.BABY, it) }
            val adult = CompanionEmotion.entries.map { sequence(pet, PetStage.ADULT, it) }
            assertEquals(4, baby.distinct().size)
            assertEquals(4, adult.distinct().size)
            baby.zip(adult).forEach { (first, second) -> assertNotEquals(first, second) }
        }
    }

    @Test fun playOverridesAlternationButRespectsEnergyAndFadesIntoCalm() {
        for (pet in flyers) for (stage in PetStage.entries) for (energy in listOf(48, 80)) {
            val motion = CompanionMotion().apply { finishExcursion(false) }
            val effects = listOf(null, EmotionalEffect(CompanionEmotion.EXCITED, .8f),
                EmotionalEffect(CompanionEmotion.EXCITED, .39f)).iterator()
            val outing = HomeInstinct(pet, stage, motion, requireNotNull(InstinctClock.create(pet, SeededPetRandom(6))),
                claimEmotion = { effects.next() })
            fun tick(currentEnergy: Int) = outing.advance(.1f, true, emptyList(), 1f, currentEnergy)
            fun next(currentEnergy: Int) {
                for (i in 1..600) if (tick(currentEnergy)) return
                fail("No outing for $pet $stage")
            }
            next(80)
            assertFalse(requireNotNull(outing.flight).gentle)
            repeat(60) { if (outing.active) tick(80) }
            next(energy)
            assertTrue(requireNotNull(outing.expression).continuesToPlay)
            repeat(15) { if (outing.expression != null) tick(energy) }
            assertEquals(energy < 60, requireNotNull(outing.flight).gentle)
            outing.cancel()
            next(energy)
            assertFalse(requireNotNull(outing.expression).continuesToPlay)
            repeat(50) { if (outing.active) tick(energy) }
            assertFalse(outing.active)
            assertFalse(effects.hasNext())
        }
    }

    @Test fun arrivalAloneReplacesCareAndAnOlderBabyEventCanBeUsedByTheAdult() {
        for (pet in flyers) {
            val store = preferences()
            var now = 2_000_000L
            val events = CompanionResponses(store, pet) { now }
            val item = HomeDecorationEntity(pet.name.lowercase(), "star_lamp", 4, 1)
            fun host(stage: PetStage) = HomeInstinct(pet, stage, CompanionMotion().apply { finishExcursion(false) },
                requireNotNull(InstinctClock.create(pet, SeededPetRandom(6))),
                claimEmotion = { CompanionEmotions(store, pet) { now }.claim(room, true) },
                onReached = { events.emotions.explored(room) })
            events.remember(desktop, CareSceneAction.PET, false)
            val baby = host(PetStage.BABY)
            baby.inspect(item, listOf(item))
            baby.advance(.1f, true, emptyList(), 1f)
            assertEquals(CompanionEmotion.CLOSE, events.emotions.snapshot(now)?.emotion)
            baby.inspect(item, listOf(item))
            for (i in 1..400) {
                baby.advance(.1f, true, listOf(item), 1f)
                if (baby.flight != null) break
            }
            assertEquals(CompanionEmotion.CURIOUS, events.emotions.snapshot(now)?.emotion)
            now += 179_999L
            assertNull(events.emotions.claim(room, true))
            val adult = host(PetStage.ADULT)
            now++
            repeat(160) { adult.advance(.1f, false, emptyList(), 1f) }
            assertNotNull(events.emotions.snapshot(now))
            for (i in 1..160) if (adult.advance(.1f, true, emptyList(), 1f)) break
            assertEquals(CompanionEmotion.CURIOUS, adult.expression?.effect?.emotion)
            adult.cancel()
            assertNull(events.emotions.claim(desktop, true))
        }
    }
}
