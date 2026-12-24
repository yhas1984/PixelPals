package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseAccent
import com.pixelpals.app.core.motion.SpecialKind
import org.json.JSONObject
import java.util.UUID

/** A missing or expired record is neutral. This never changes the pet's health or bond. */
enum class CompanionEmotion(val minutes: Int) {
    SERENE(30), EXCITED(30), CURIOUS(15), CLOSE(60);

    companion object {
        internal fun supports(pet: PetType): Boolean = CompanionBond.supports(pet) ||
            InstinctClock.supportsContinuity(pet)

        internal fun after(action: CareSceneAction): CompanionEmotion? = when (action) {
            CareSceneAction.PLAY -> EXCITED
            CareSceneAction.PET -> CLOSE
            CareSceneAction.CLEAN, CareSceneAction.FEED, CareSceneAction.REST -> SERENE
            CareSceneAction.MEDICINE -> null
        }
    }
}

internal data class EmotionalEffect(val emotion: CompanionEmotion, val strength: Float, val special: SpecialKind? = null) {
    fun pauseAccent(): PauseAccent = PauseAccent(when (emotion) {
        CompanionEmotion.SERENE -> PauseAccent.Kind.SETTLE
        CompanionEmotion.CLOSE -> PauseAccent.Kind.NESTLE
        CompanionEmotion.CURIOUS -> PauseAccent.Kind.INSPECT
        CompanionEmotion.EXCITED -> if (strength >= .4f) PauseAccent.Kind.PLAY else PauseAccent.Kind.SETTLE
    }, strength, special)
}

/** An immutable event, shared by both views and both growth stages. */
data class EmotionalState(
    val pet: PetType,
    val emotion: CompanionEmotion,
    val origin: CareSceneOrigin,
    val intensity: Float,
    val startedAt: Long,
    val eventId: String,
) {
    internal fun effect(now: Long): EmotionalEffect? {
        if (!CompanionEmotion.supports(pet) || startedAt <= 0L || now < startedAt ||
            !intensity.isFinite() || intensity <= 0f || intensity > 1f ||
            eventId.length !in 1..96 || eventId.isBlank()) return null
        val age: Long = now - startedAt
        val duration: Long = emotion.minutes * 60_000L
        if (age >= duration) return null
        return EmotionalEffect(emotion, intensity * ((duration - age).toFloat() / duration))
    }

    internal fun ready(surface: CareSceneOrigin, now: Long): Boolean {
        val delay: Long = if (surface == origin) SharedFeeling.LIFETIME else SharedFeeling.THANKS_WINDOW
        return now >= startedAt && now - startedAt >= delay
    }

    internal fun toJson(): JSONObject = JSONObject()
        .put("pet", pet.name).put("emotion", emotion.name).put("origin", origin.name)
        .put("intensity", intensity.toDouble()).put("startedAt", startedAt).put("eventId", eventId)

    companion object {
        internal fun fromJson(json: JSONObject): EmotionalState = EmotionalState(
            PetType.valueOf(json.getString("pet")),
            CompanionEmotion.valueOf(json.getString("emotion")),
            CareSceneOrigin.valueOf(json.getString("origin")),
            json.getDouble("intensity").toFloat(), json.getLong("startedAt"), json.getString("eventId")
        )
    }
}

/** SharedPreferences publishes apply() in memory immediately. Serialize claims with writes and restores. */
internal class CompanionEmotions(
    private val store: SharedPreferences,
    private val pet: PetType,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val key: String = "emotion_${pet.name}"
    private val lastEvent: String = key + "_event"
    private val consumedThrough: String = key + "_consumed"
    private val checkedAt: String = key + "_checked"

    /** Called under the same lock as the encounter, using the same editor. */
    fun record(state: EmotionalState, editor: SharedPreferences.Editor): Boolean {
        if (state.pet != pet || state.effect(state.startedAt) == null ||
            store.getString(lastEvent, null) == state.eventId) return false
        editor.putString(key, state.toJson().toString()).putString(lastEvent, state.eventId)
            .putLong(checkedAt, state.startedAt)
        return true
    }

    fun explored(surface: CareSceneOrigin): Unit = synchronized(store) {
        val state = EmotionalState(pet, CompanionEmotion.CURIOUS, surface, .85f, clock(), UUID.randomUUID().toString())
        val editor: SharedPreferences.Editor = store.edit()
        if (record(state, editor)) editor.apply()
    }

    private fun pending(now: Long): EmotionalState? {
        val raw: String = store.getString(key, null) ?: return null
        val state: EmotionalState? = runCatching { EmotionalState.fromJson(JSONObject(raw)) }.getOrNull()
        if (state == null || state.pet != pet || state.effect(now) == null ||
            now < store.getLong(checkedAt, 0L)) {
            store.edit().remove(key).apply()
            return null
        }
        return state
    }

    fun snapshot(now: Long): EmotionalState? = synchronized(store) { pending(now) }

    /** Only a visible, eligible automatic outing may spend the event. Never called by the draw loop. */
    fun claim(surface: CareSceneOrigin, allowPlay: Boolean): EmotionalEffect? = synchronized(store) {
        val now: Long = clock()
        val state: EmotionalState = pending(now) ?: return null
        if (!state.ready(surface, now) || (!allowPlay && state.emotion == CompanionEmotion.EXCITED)) {
            store.edit().putLong(checkedAt, now).apply()
            return null
        }
        store.edit().remove(key).putLong(consumedThrough, maxOf(state.startedAt,
            store.getLong(consumedThrough, 0L))).apply()
        state.effect(now)
    }

    /** An old backup has no pending emotion. Never bring a consumed decision back from a snapshot. */
    fun restore(state: EmotionalState?, exportedAt: Long): Unit = synchronized(store) {
        val editor: SharedPreferences.Editor = store.edit().remove(key).remove(CompanionResponses.encounterKey(pet))
        val now: Long = clock()
        if (state != null && state.pet == pet && state.effect(now) != null && state.effect(exportedAt) != null &&
            exportedAt <= now && state.startedAt > store.getLong(consumedThrough, 0L)) {
            editor.putString(key, state.toJson().toString()).putLong(checkedAt, now)
                .putString(lastEvent, state.eventId)
        }
        editor.apply()
    }
}
