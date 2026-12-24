package com.pixelpals.app.feature.home

import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.PetMood

/** A snapshot stays fixed throughout the round trip, including across local midnight. */
internal data class FurnitureMemory(
    val days: Int = 0,
    val feeling: CompanionEmotion? = null,
    val childhood: CompanionEmotion? = null,
) {
    val favorite: Boolean get() = days >= FAVORITE_DAYS
    val known: Boolean get() = days > 0 || childhood != null
    val intensity: Float get() = when {
        favorite -> 1f
        days >= 2 -> .76f
        known -> .56f
        else -> 0f
    }
    val tempo: Float get() = 1f + intensity * when (feeling) {
        CompanionEmotion.EXCITED -> .09f
        CompanionEmotion.SERENE -> -.14f
        CompanionEmotion.CLOSE -> -.11f
        CompanionEmotion.CURIOUS -> -.05f
        null -> 0f
    }
    fun recallsChildhood(stage: PetStage): Boolean = stage == PetStage.ADULT && childhood != null

    companion object {
        const val FAVORITE_DAYS: Int = 3
        const val SIGNATURE: String = "signature"
        fun associate(mood: PetMood?, emotion: CompanionEmotion?, quiet: Boolean): CompanionEmotion =
            emotion ?: when {
                quiet -> CompanionEmotion.SERENE
                mood == PetMood.EXCITED -> CompanionEmotion.EXCITED
                mood == PetMood.HAPPY -> CompanionEmotion.CLOSE
                else -> CompanionEmotion.CURIOUS
            }
    }
}

/** At most one observation per local date. Only the childhood association survives the rolling window. */
internal class FurnitureHistory(data: Set<String>, private val today: Long) {
    private val visits: MutableMap<Long, CompanionEmotion> = mutableMapOf()
    private var childhood: CompanionEmotion? = null
    private val earlyDays: MutableSet<Long> = mutableSetOf()
    init {
        for (entry: String in data) {
            val name: String = entry.substringAfter(':', "")
            val value: CompanionEmotion = CompanionEmotion.entries.firstOrNull { it.name == name } ?: continue
            val key: String = entry.substringBefore(':')
            if (key == CHILDHOOD) childhood = value
            val date: Long = key.removePrefix("b").toLongOrNull() ?: continue
            if (date !in today - HabitSchedule.WINDOW + 1..today) continue
            visits[date] = value
            if (key.startsWith('b')) earlyDays.add(date)
        }
    }

    /** Recency breaks ties without depending on the iteration order of SharedPreferences. */
    fun snapshot(): FurnitureMemory {
        return FurnitureMemory(visits.size, dominant(visits.keys) ?: childhood, childhood)
    }

    private fun dominant(days: Set<Long>): CompanionEmotion? {
        val recent: List<CompanionEmotion> = days.sortedDescending().map(visits::getValue)
        val counts: Map<CompanionEmotion, Int> = recent.groupingBy { it }.eachCount()
        return recent.maxByOrNull { counts.getValue(it) }
    }

    fun record(stage: PetStage, feeling: CompanionEmotion): Set<String> {
        if (visits.putIfAbsent(today, feeling) == null && stage == PetStage.BABY) earlyDays.add(today)
        if (childhood == null && earlyDays.size >= FurnitureMemory.FAVORITE_DAYS) {
            childhood = dominant(earlyDays)
        }
        val result: MutableSet<String> = visits.mapTo(mutableSetOf()) { (day, value) ->
            if (day in earlyDays) "b$day:$value" else "$day:$value"
        }
        childhood?.let { result.add("$CHILDHOOD:$it") }
        return result
    }

    private companion object {
        const val CHILDHOOD: String = "baby"
    }
}
