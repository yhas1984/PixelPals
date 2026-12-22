package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Main-thread access shared by both hosts. Read at decisions, never in the drawing loop. */
internal class SharedHabits(private val store: SharedPreferences, private val pet: PetType) {
    private val samplesKey: String = "habits_${pet.name}"
    private val offeredKey: String = "habit_offer_${pet.name}"

    private fun localTime(now: Long): LocalDateTime = Instant.ofEpochMilli(now)
        .atZone(ZoneId.systemDefault()).toLocalDateTime()

    private fun samples(): List<HabitSample> =
        store.getStringSet(samplesKey, null).orEmpty().mapNotNull(HabitSample::decode)

    private fun schedule(time: LocalDateTime): HabitSchedule = HabitSchedule(samples(), time.toLocalDate().toEpochDay())

    fun playDays(today: Long): MutableSet<Long> = samples().filter {
        it.action == CareSceneAction.PLAY && it.day in today - HabitSchedule.WINDOW + 1..today
    }.mapTo(mutableSetOf()) { it.day }

    fun record(action: CareSceneAction, now: Long, edit: SharedPreferences.Editor): Unit {
        if (!CompanionBond.supports(pet) || now <= 0L) return
        val time: LocalDateTime = localTime(now)
        val sample: HabitSample = HabitSample.at(time, action) ?: return
        edit.putStringSet(samplesKey, schedule(time).record(sample))
    }

    fun current(now: Long): SharedHabit? {
        if (!CompanionBond.supports(pet)) return null
        val time: LocalDateTime = localTime(now)
        return schedule(time).current(HabitSample.slotOf(time))
    }

    fun highlights(now: Long): List<SharedHabit> = if (CompanionBond.supports(pet))
        schedule(localTime(now)).highlights() else emptyList()

    fun canOffer(now: Long): Boolean {
        val lastOffer: Long = store.getLong(offeredKey, 0L)
        val lastEncounter: Long = store.getLong(CompanionResponses.encounterKey(pet), 0L)
        return listOf(lastOffer, lastEncounter).none { it > 0L && now - it in 0 until PAUSE_MS }
    }

    fun markOffered(now: Long): Unit {
        store.edit().putLong(offeredKey, now).apply()
    }

    private companion object {
        const val PAUSE_MS: Long = 90 * 60_000L
    }
}
