package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.care.scene.CareSceneRequest
import com.pixelpals.app.core.care.scene.CareSceneResult
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import java.util.UUID

/** One recent encounter per companion. A handoff can echo the mood, never replay the reward. */
internal data class SharedFeeling(
    val action: CareSceneAction,
    val origin: CareSceneOrigin,
    val answered: Boolean,
    val startedAt: Long,
    val seen: Int = 0,
) {
    fun cue(surface: CareSceneOrigin, now: Long): ContextCue? {
        val age: Long = now - startedAt
        if (age !in 0L until LIFETIME || seen and bit(surface) != 0) return null
        if (answered && seen == 0 && age < THANKS_WINDOW) return ContextCue.GRATITUDE
        if (origin != surface || answered) return ContextCue.REMEMBER
        return null
    }

    fun markSeen(surface: CareSceneOrigin): Int = seen or bit(surface)
    private fun bit(surface: CareSceneOrigin): Int = if (surface == CareSceneOrigin.ROOM) 1 else 2

    fun tempo(now: Long): Float {
        val age: Long = now - startedAt
        if (age !in 0L until LIFETIME) return 1f
        val change: Float = when (action) {
            CareSceneAction.PLAY -> .09f
            CareSceneAction.FEED -> .035f
            CareSceneAction.REST, CareSceneAction.PET -> -.07f
            else -> -.03f
        }
        return 1f + change * (1f - age.toFloat() / LIFETIME) * if (answered) 1f else .65f
    }

    companion object {
        const val LIFETIME: Long = 180_000L
        const val THANKS_WINDOW: Long = 45_000L
    }
}

/** Positive evidence only. Repeated answers influence social invitations, never health priorities. */
internal object ResponsePreference {
    fun update(score: Int, action: CareSceneAction): Int = when (action) {
        CareSceneAction.PLAY -> (score + 1).coerceAtMost(3)
        CareSceneAction.PET -> (score - 1).coerceAtLeast(-3)
        else -> score
    }

    fun preferred(score: Int): BondMoment? = when {
        score >= 2 -> BondMoment.PLAY
        score <= -2 -> BondMoment.PET
        else -> null
    }
}

/** Accessed on the main thread. Both hosts share the same preference file, including after recreation. */
internal class CompanionResponses(
    private val store: SharedPreferences,
    private val pet: PetType,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val prefix: String = "response_${pet.name}_"
    private val habits: SharedHabits = SharedHabits(store, pet)
    val emotions: CompanionEmotions = CompanionEmotions(store, pet, clock)
    private val scoreKey: String = prefix + "score"
    private val timeKey: String = encounterKey(pet)
    private val seenKey: String = prefix + "seen"
    private var nextRead: Long = 0L
    private var recent: SharedFeeling? = null
    val preferred: BondMoment? get() = ResponsePreference.preferred(store.getInt(scoreKey, 0))
    var tempo: Float = 1f
        private set

    fun completed(request: CareSceneRequest, result: CareSceneResult): Unit {
        if (request.pet != pet || result !is CareSceneResult.Completed || result.didWake ||
            (result.after.condition != PetCondition.HEALTHY && result.after.condition != PetCondition.AT_RISK) ||
            result.after.petId != pet.name.lowercase() || result.before.petId != result.after.petId) return
        remember(request.origin, request.action, request.answersSignal, request.id)
    }

    fun remember(origin: CareSceneOrigin, action: CareSceneAction, answered: Boolean,
                 eventId: String = UUID.randomUUID().toString()): Unit = synchronized(store) {
        val emotion: CompanionEmotion = CompanionEmotion.after(action) ?: return
        val now: Long = clock()
        val state = EmotionalState(pet, emotion, origin, if (answered) 1f else .8f, now, eventId)
        val edit: SharedPreferences.Editor = store.edit()
        if (!emotions.record(state, edit)) return
        habits.record(action, now, edit)
        // The second group learns play times independently from social invitations.
        if (!CompanionBond.supports(pet)) {
            edit.apply()
            return
        }
        edit.putLong(timeKey, now).putString(prefix + "action", action.name)
            .putBoolean(prefix + "room", origin == CareSceneOrigin.ROOM)
            .putBoolean(prefix + "answered", answered).putInt(seenKey, 0)
        if (answered) edit.putInt(scoreKey, ResponsePreference.update(store.getInt(scoreKey, 0), action))
        edit.apply()
        nextRead = 0L
    }

    private fun read(now: Long): SharedFeeling? {
        val time: Long = store.getLong(timeKey, -1L)
        if (time < 0L || now - time !in 0L until SharedFeeling.LIFETIME) return null
        val name: String? = store.getString(prefix + "action", null)
        val action: CareSceneAction = CareSceneAction.entries.firstOrNull { it.name == name } ?: return null
        val origin: CareSceneOrigin = if (store.getBoolean(prefix + "room", false)) CareSceneOrigin.ROOM
            else CareSceneOrigin.OVERLAY
        return SharedFeeling(action, origin, store.getBoolean(prefix + "answered", false), time, store.getInt(seenKey, 0))
    }

    /** A host may prepare its posture without claiming a response that has not been shown. */
    fun hasPending(surface: CareSceneOrigin, now: Long = clock()): Boolean {
        if (now >= nextRead || nextRead - now > READ_INTERVAL) {
            recent = read(now)
            nextRead = now + READ_INTERVAL
            tempo = recent?.tempo(now) ?: 1f
        }
        return recent?.cue(surface, now) != null
    }

    /** Poll only while visible. Claims are rechecked synchronously, including after a surface change. */
    fun advance(surface: CareSceneOrigin, ready: Boolean, actor: ContextReactions): ContextPose? {
        val now: Long = clock()
        if (!hasPending(surface, now) || !ready || !actor.canRespond) return null
        val current: SharedFeeling = read(now) ?: return null
        val cue: ContextCue = current.cue(surface, now) ?: return null
        val seen: Int = current.markSeen(surface)
        store.edit().putInt(seenKey, seen).apply()
        recent = current.copy(seen = seen)
        return actor.respond(cue, current.action)
    }

    companion object {
        private const val READ_INTERVAL: Long = 500L
        fun encounterKey(pet: PetType): String = "response_${pet.name}_time"
    }
}
