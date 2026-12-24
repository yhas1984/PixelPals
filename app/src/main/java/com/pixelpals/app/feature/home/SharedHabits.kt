package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.motion.PauseGesture
import com.pixelpals.app.core.rest.PetRestSchedule
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Main-thread access shared by both hosts. Read at decisions, never in the drawing loop. */
internal class SharedHabits(private val store: SharedPreferences, private val pet: PetType,
                           private val zone: () -> ZoneId = ZoneId::systemDefault) {
    private val samplesKey: String = "habits_${pet.name}"
    private val offeredKey: String = "habit_offer_${pet.name}"
    private val ritualDay = "ritual_day_${pet.name}"
    private val ritualTime = "ritual_time_${pet.name}"
    private val ritualAction = "ritual_action_${pet.name}"
    private val responseTime = "ritual_response_${pet.name}"
    private val isInstinct: Boolean = InstinctClock.supportsRituals(pet)
    private val supported: Boolean = isInstinct || CompanionBond.supports(pet)
    private val encounterKey: String = if (isInstinct) "habit_encounter_${pet.name}" else CompanionResponses.encounterKey(pet)

    private fun localTime(now: Long): LocalDateTime = Instant.ofEpochMilli(now)
        .atZone(zone()).toLocalDateTime()

    private fun samples(): List<HabitSample> =
        store.getStringSet(samplesKey, null).orEmpty().mapNotNull(HabitSample::decode)

    private fun schedule(time: LocalDateTime): HabitSchedule = HabitSchedule(samples(), time.toLocalDate().toEpochDay())

    fun playDays(today: Long): MutableSet<Long> = samples().filter {
        it.action == CareSceneAction.PLAY && it.day in today - HabitSchedule.WINDOW + 1..today
    }.mapTo(mutableSetOf()) { it.day }

    fun record(action: CareSceneAction, now: Long, edit: SharedPreferences.Editor): Unit {
        if (!supported || now <= 0L) return
        if (isInstinct) {
            edit.putLong(encounterKey, now)
            if (action != CareSceneAction.PLAY) return
        }
        val time: LocalDateTime = localTime(now)
        val sample: HabitSample = HabitSample.at(time, action) ?: return
        // A trip across the date line can move the local date back by two days.
        // Keep those samples without voting with them until the calendar catches up.
        val history = samples()
        val kept = HabitSchedule(history, sample.day).record(sample).toMutableSet()
        for (prior in history) if (prior.day in sample.day + 1..sample.day + 2) kept.add(prior.encode())
        edit.putStringSet(samplesKey, kept)
        val shown = store.getLong(ritualTime, 0L)
        if (shown > 0 && now - shown in 0..REPLY_MS && store.getLong(responseTime, 0L) < shown &&
            store.getString(ritualAction, null) == action.name) edit.putLong(responseTime, now)
    }

    internal fun lastEncounter(): Long = store.getLong(encounterKey, 0L)

    internal fun lastResponse(): Long = store.getLong(responseTime, 0L)

    /** A real answer can still shape practice if the short emotion expired during a break. */
    fun recentlyPlayedTogether(now: Long): Boolean {
        val answered = lastResponse()
        return isInstinct && answered > 0L && now - answered in 0 until PAUSE_MS
    }

    fun ritual(habit: SharedHabit, now: Long, rest: PetRestSchedule): CompanionRitual? =
        CompanionRitual.match(pet, habit, localTime(now).toLocalTime().toSecondOfDay() / 60, rest)

    fun description(now: Long, rest: PetRestSchedule): CompanionRitual? {
        if (!supported) return null
        val schedule = schedule(localTime(now))
        return (0 until HabitSample.SLOTS).firstNotNullOfOrNull { slot ->
            val habit = schedule.current(slot) ?: return@firstNotNullOfOrNull null
            if (habit.score < CompanionRitual.MIN_SCORE) null
            else CompanionRitual.match(pet, habit, slot * HabitSample.MINUTES, rest)
        }
    }

    /** Called at a planted pause. Failed starts leave today's ritual available to either host. */
    fun startInstinct(now: Long, rest: PetRestSchedule, energy: Int, start: () -> Boolean): CompanionRitual? {
        val minimum = when {
            PauseGesture.supports(pet) -> PauseGesture.STORY_ENERGY
            FlightGesture.supports(pet) -> FlightGesture.GENTLE_ENERGY
            else -> 50
        }
        if (!isInstinct || energy < minimum || !canOffer(now)) return null
        val habit: SharedHabit = current(now) ?: return null
        val learned: CompanionRitual = ritual(habit, now, rest) ?: return null
        return learned.takeIf { present(habit, now, start) }
    }

    fun clearInstinct(edit: SharedPreferences.Editor): Unit {
        if (!isInstinct) return
        edit.remove(samplesKey).remove(offeredKey).remove(ritualDay).remove(ritualTime)
            .remove(ritualAction).remove(responseTime).remove(encounterKey)
    }

    /** Re-check and claim on the same preferences shared by the two views, including after recreation. */
    fun present(habit: SharedHabit, now: Long, reserve: () -> Boolean): Boolean = synchronized(store) {
        val day = localTime(now).toLocalDate().toEpochDay()
        if (habit.score < CompanionRitual.MIN_SCORE || store.getLong(ritualDay, Long.MIN_VALUE) >= day ||
            !canOffer(now) || current(now) != habit || !reserve()) return false
        store.edit().putLong(ritualDay, day).putLong(ritualTime, now)
            .putString(ritualAction, habit.action.name).putLong(offeredKey, now).apply()
        true
    }

    fun current(now: Long): SharedHabit? {
        if (!supported) return null
        val time: LocalDateTime = localTime(now)
        return schedule(time).current(HabitSample.slotOf(time))
    }

    fun highlights(now: Long): List<SharedHabit> = if (supported)
        schedule(localTime(now)).highlights() else emptyList()

    fun canOffer(now: Long): Boolean {
        val lastOffer: Long = store.getLong(offeredKey, 0L)
        val lastEncounter: Long = lastEncounter()
        return listOf(lastOffer, lastEncounter).none { it > 0L && now - it < PAUSE_MS }
    }

    fun markOffered(now: Long): Unit {
        store.edit().putLong(offeredKey, now).apply()
    }

    private companion object {
        const val PAUSE_MS: Long = 90 * 60_000L
        const val REPLY_MS: Long = 120_000L
    }
}
