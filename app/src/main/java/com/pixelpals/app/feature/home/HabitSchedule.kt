package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import java.time.LocalDateTime
import kotlin.math.abs

/** Local half-hours, without an exact timestamp or a log of app usage. */
internal data class HabitSample(val day: Long, val slot: Int, val action: CareSceneAction) {
    fun encode(): String = "$day:$slot:${action.name}"

    companion object {
        const val SLOTS: Int = 48
        const val MINUTES: Int = 30
        private val activities: Set<CareSceneAction> = setOf(CareSceneAction.PLAY, CareSceneAction.PET,
            CareSceneAction.FEED, CareSceneAction.REST)

        fun at(time: LocalDateTime, action: CareSceneAction): HabitSample? {
            if (action !in activities) return null
            return HabitSample(time.toLocalDate().toEpochDay(), slotOf(time), action)
        }

        fun slotOf(time: LocalDateTime): Int = (time.hour * 60 + time.minute) / MINUTES

        fun decode(encoded: String): HabitSample? {
            val parts: List<String> = encoded.split(':')
            if (parts.size != 3) return null
            val day: Long = parts[0].toLongOrNull() ?: return null
            val slot: Int = parts[1].toIntOrNull()?.takeIf { it in 0 until SLOTS } ?: return null
            val action: CareSceneAction = activities.firstOrNull { it.name == parts[2] } ?: return null
            return HabitSample(day, slot, action)
        }
    }
}

internal data class SharedHabit(val action: CareSceneAction, val slot: Int, val days: Int, val score: Int) {
    val invitation: Invitation? get() = when (action) {
        CareSceneAction.PLAY -> Invitation.GAME
        CareSceneAction.PET -> Invitation.CUDDLE
        else -> null
    }
}

/** Count a date once, even if a game spans slots or moves between the room and desktop. */
internal class HabitSchedule(samples: Collection<HabitSample>, private val today: Long) {
    private val history: List<HabitSample> = samples.filter { it.day in today - WINDOW + 1..today }

    fun record(sample: HabitSample): Set<String> = (history + sample).mapTo(mutableSetOf(), HabitSample::encode)

    fun current(slot: Int): SharedHabit? {
        val votes: MutableMap<CareSceneAction, MutableMap<Long, Int>> = mutableMapOf()
        for (sample: HabitSample in history) {
            val difference: Int = sample.slot - slot
            // Bind the two sides of midnight to the same visit.
            val day: Long = when (difference) {
                HabitSample.SLOTS - 1 -> sample.day + 1
                1 - HabitSample.SLOTS -> sample.day - 1
                in -1..1 -> sample.day
                else -> continue
            }
            if (day !in today - WINDOW + 1..today) continue
            val byDate: MutableMap<Long, Int> = votes.getOrPut(sample.action) { mutableMapOf() }
            // Each day of absence removes one point per date. A precise time breaks close ties.
            val weight: Int = (WINDOW - (today - day)).toInt() + if (difference == 0) 1 else 0
            byDate[day] = maxOf(byDate[day] ?: 0, weight)
        }
        val candidates: List<SharedHabit> = votes.mapNotNull { (action, dates) ->
            if (dates.size < MIN_DAYS || dates.keys.max() <= today - RECENT) null
            else SharedHabit(action, slot, dates.size, dates.values.sum())
        }
        val best: SharedHabit = candidates.maxByOrNull { it.score } ?: return null
        return best.takeIf { candidates.count { candidate -> candidate.score == best.score } == 1 }
    }

    /** Prefer a real encounter time. The overlap between two routines can outscore both. */
    fun highlights(): List<SharedHabit> = (0 until HabitSample.SLOTS).mapNotNull(::current)
        .groupBy { it.action }.values.map { group ->
            group.maxWith(compareBy<SharedHabit> { habit ->
                history.any { it.action == habit.action && it.slot == habit.slot }
            }.thenBy { it.score })
        }.sortedBy { it.slot }

    companion object {
        const val WINDOW: Long = 14L
        const val MIN_DAYS: Int = 3
        private const val RECENT: Long = 7L
    }
}
