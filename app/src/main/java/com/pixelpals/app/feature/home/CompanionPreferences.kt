package com.pixelpals.app.feature.home

import android.content.Context
import com.pixelpals.app.core.care.scene.CareSceneAction
import java.time.Instant
import java.time.ZoneId
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.data.prefs.PetGrowthStore

class CompanionPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("pixelpals_companion", Context.MODE_PRIVATE)
    private val growth: PetGrowthStore = PetGrowthStore(context)

    /** Local to the room, independent of the care counter and shared across growth stages. */
    internal fun rememberRoomToy(pet: PetType, id: String): Unit {
        val key: String = "room_toy_${pet.name}"
        val edit = preferences.edit().putString(key, id)
        if (preferences.getString(key, null) == id) edit.putString(key + "_learned", id)
        edit.apply()
    }

    /** Separate from care and shared rituals. Only completed player-led visits vote. */
    internal fun signatureHistory(pet: PetType): List<HabitSample> =
        preferences.getStringSet("signature_days_${pet.name}", null).orEmpty().mapNotNull(HabitSample::decode)

    internal fun rememberSignature(pet: PetType, now: Long): Unit {
        val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val sample = HabitSample.at(time, CareSceneAction.PLAY) ?: return
        val samples = HabitSchedule(signatureHistory(pet), sample.day).record(sample)
        preferences.edit().putStringSet("signature_days_${pet.name}", samples).apply()
    }

    internal fun signatureContext(pet: PetType, personality: LearnedPersonality, now: Long): SignatureContext? {
        val last = preferences.getLong("signature_last_${pet.name}", 0L)
        if (last > 0L && now - last in 0 until SignatureInitiative.COOLDOWN_MS) return null
        val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val schedule = HabitSchedule(signatureHistory(pet), time.toLocalDate().toEpochDay())
        val familiar = schedule.current(HabitSample.slotOf(time)) != null
        return SignatureContext(personality, emotions(pet).snapshot(now)?.effect(now),
            habits(pet).current(now)?.action, familiar, time.hour,
            furnitureMemory(pet, FurnitureMemory.SIGNATURE, now))
    }

    internal fun markSignatureStarted(pet: PetType, now: Long): Unit {
        preferences.edit().putLong("signature_last_${pet.name}", now).apply()
    }

    private fun memoryKey(pet: PetType, item: String): String = "room_memory_${pet.name}_$item"

    private fun history(pet: PetType, item: String, day: Long): FurnitureHistory =
        FurnitureHistory(preferences.getStringSet(memoryKey(pet, item), null).orEmpty(), day)

    internal fun furnitureMemory(pet: PetType, item: String, now: Long): FurnitureMemory {
        val day: Long = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return history(pet, item, day).snapshot()
    }

    internal fun completeVisit(pet: PetType, item: String, stage: PetStage, mood: PetMood?, now: Long): Unit {
        val time = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        val feeling = emotions(pet).snapshot(now)?.effect(now)?.emotion
        val association = FurnitureMemory.associate(mood, feeling, time.hour < 7 || time.hour >= 21)
        val data = history(pet, item, time.toLocalDate().toEpochDay()).record(stage, association)
        preferences.edit().putStringSet(memoryKey(pet, item), data).apply()
    }

    internal fun preferredFurniture(pet: PetType, ids: List<String>, now: Long): String? {
        val last: String? = familiarFurniture(pet)?.takeIf { it in ids }
        val day: Long = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        var preferred: String? = last
        var best: Int = FurnitureMemory.FAVORITE_DAYS - 1
        for (id: String in ids) {
            val count: Int = history(pet, id, day).snapshot().days
            if (count > best || (count == best && id == last)) {
                preferred = id
                best = count
            }
        }
        return preferred
    }

    internal fun rememberFurniture(pet: PetType, id: String): Unit {
        preferences.edit().putString("room_furniture_${pet.name}", id).apply()
    }

    internal fun familiarFurniture(pet: PetType): String? =
        preferences.getString("room_furniture_${pet.name}", null)

    internal fun learnedRoomToy(pet: PetType): String? =
        preferences.getString("room_toy_${pet.name}_learned", null)

    internal fun emotionalGrowth(pet: PetType, now: Long, days: Int): EmotionalGrowth? {
        if (!GrowthFeature.enabled || !growth.hasRecord(pet)) return null
        return EmotionalGrowth.derive(growth.stageOf(pet), growth.startedAt(pet), growth.evolvedAt(pet),
            growth.childhood(pet), now, days)
    }

    /** Both surfaces run on the main thread. Claim only when the greeting can actually start. */
    internal fun claimChildhood(pet: PetType, evolvedAt: Long): Boolean {
        val key: String = "childhood_seen_${pet.name}"
        if (evolvedAt <= 0L || preferences.getLong(key, 0L) == evolvedAt) return false
        preferences.edit().putLong(key, evolvedAt).apply()
        return true
    }
    /** Both hosts reserve a visible memory under the same lock, only at a safe stop. */
    internal fun claimInstinctRecall(pet: PetType, day: Long, evolution: Long?): Boolean = synchronized(preferences) {
        val daily: String = "instinct_recall_${pet.name}"
        val childhood: String = "childhood_seen_${pet.name}"
        if (evolution != null) {
            if (preferences.getLong(childhood, 0L) == evolution) return false
        } else if (preferences.getLong(daily, Long.MIN_VALUE) >= day) return false
        val editor = preferences.edit().putLong(daily, day)
        if (evolution != null) editor.putLong(childhood, evolution)
        editor.apply()
        true
    }

    internal fun responses(pet: PetType): CompanionResponses = CompanionResponses(preferences, pet)
    internal fun emotions(pet: PetType): CompanionEmotions = CompanionEmotions(preferences, pet)
    internal fun story(pet: PetType): InstinctStory = InstinctStory(preferences, pet)
    internal fun pendingEmotions(now: Long): List<EmotionalState> =
        PetType.entries.filter(CompanionEmotion::supports).mapNotNull { emotions(it).snapshot(now) }

    internal fun restoreEmotions(states: List<EmotionalState>, exportedAt: Long) {
        // Story checkpoints are local. Do not mix the previous game with an imported one.
        val editor: android.content.SharedPreferences.Editor = preferences.edit()
        for (pet in PetType.entries) specialMoments(pet).clear(editor)
        PetType.entries.filter(InstinctClock::supportsContinuity).forEach {
            editor.remove(InstinctStory.keyFor(it))
            habits(it).clearInstinct(editor)
        }
        editor.apply()
        for (pet in PetType.entries.filter(CompanionEmotion::supports)) {
            emotions(pet).restore(states.singleOrNull { it.pet == pet }, exportedAt)
        }
    }
    internal fun habits(pet: PetType): SharedHabits = SharedHabits(preferences, pet)
    internal fun specialMoments(pet: PetType): SpecialMoments = SpecialMoments(preferences, pet)
    internal fun favoriteSpot(pet: PetType, desktop: Boolean): Float? =
        preferences.getFloat("spot_${pet.name}_$desktop", -1f).takeIf { it in 0.08f..0.92f }

    internal fun gingerCorner(desktop: Boolean): RitualCorner {
        val pending = preferences.getFloat("ginger_candidate_$desktop", -1f).takeIf { it in 0.08f..0.92f }
        val known = preferences.getFloat("ginger_corner_$desktop", -1f).takeIf { it in 0.08f..0.92f }
        return RitualCorner(pending ?: known ?: favoriteSpot(PetType.GINGER, desktop), pending != null)
    }

    /** Only a second confirmed caress near a new spot replaces the established corner. */
    internal fun confirmGingerCorner(desktop: Boolean, fraction: Float) {
        if (!fraction.isFinite()) return
        val here = fraction.coerceIn(.08f, .92f)
        val known = preferences.getFloat("ginger_corner_$desktop", -1f)
        val candidate = preferences.getFloat("ginger_candidate_$desktop", -1f)
        val edit = preferences.edit()
        if (known < 0f || kotlin.math.abs(known - here) < .15f || kotlin.math.abs(candidate - here) < .15f) {
            edit.putFloat("ginger_corner_$desktop", here).remove("ginger_candidate_$desktop")
        } else edit.putFloat("ginger_candidate_$desktop", here)
        edit.apply()
    }

    /** Learn from deliberate encounters, never from a walk generated by the pet itself. */
    internal fun rememberSpot(pet: PetType, desktop: Boolean, fraction: Float) {
        if (!CompanionBond.supports(pet) || !fraction.isFinite()) return
        val here = fraction.coerceIn(.08f, .92f)
        val previous = favoriteSpot(pet, desktop)
        val spot = if (previous == null) here else previous * .65f + here * .35f
        preferences.edit().putFloat("spot_${pet.name}_$desktop", spot).apply()
    }

    internal fun lastSeen(pet: PetType): Long = preferences.getLong("last_seen_${pet.name}", 0L)
    internal fun markSeen(pet: PetType, now: Long) {
        preferences.edit().putLong("last_seen_${pet.name}", now).apply()
    }
    var userName: String
        get() = preferences.getString("user_name", "").orEmpty()
        set(value) { preferences.edit().putString("user_name", value).apply() }
    val firstHomePet: String? get() = preferences.getString("first_home_pet", null)
    fun canShowGrowthFor(petId: String): Boolean = hasSeenIntroduction && firstHomePet != petId
    val hasCompletedFirstHomeCare: Boolean get() = preferences.getBoolean("first_home_care", false)
    fun beginFirstHome(petId: String) {
        preferences.edit().putString("first_home_pet", petId).putBoolean("first_home_care", false).apply()
    }
    fun completeFirstHomeCare(petId: String) {
        if (firstHomePet == petId) preferences.edit().putBoolean("first_home_care", true).apply()
    }
    fun finishFirstHome() {
        preferences.edit().remove("first_home_pet").remove("first_home_care").apply()
    }
    var restSchedule: com.pixelpals.app.core.rest.PetRestSchedule
        get() = com.pixelpals.app.core.rest.PetRestSchedule(
            enabled = preferences.getBoolean("rest_schedule_enabled", true),
            followDoNotDisturb = preferences.getBoolean("rest_follow_dnd", true),
            startMinute = preferences.getInt("rest_start_minute", 23 * 60).coerceIn(0, 1439),
            endMinute = preferences.getInt("rest_end_minute", 7 * 60).coerceIn(0, 1439),
        )
        set(value) {
            preferences.edit().putBoolean("rest_schedule_enabled", value.enabled)
                .putBoolean("rest_follow_dnd", value.followDoNotDisturb)
                .putInt("rest_start_minute", value.startMinute)
                .putInt("rest_end_minute", value.endMinute).apply()
        }
    var sound: Boolean
        get() = preferences.getBoolean("sound", true)
        set(value) { preferences.edit().putBoolean("sound", value).apply() }
    var haptics: Boolean
        get() = preferences.getBoolean("haptics", true)
        set(value) { preferences.edit().putBoolean("haptics", value).apply() }
    var reducedMotion: Boolean
        get() = preferences.getBoolean("reduced_motion", false)
        set(value) { preferences.edit().putBoolean("reduced_motion", value).apply() }
    var hasSeenIntroduction: Boolean
        get() = preferences.getBoolean("introduction", false)
        set(value) { preferences.edit().putBoolean("introduction", value).apply() }
}
