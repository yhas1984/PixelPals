package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.database.CompanionJournalEntity
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

internal data class SharedMoment(val action: BondMoment, val daysAgo: Int, val ritualDays: Int = 0) {
    val isRitual: Boolean get() = ritualDays > 0
}

/** Read the existing diary, never an ambient animation or an unaccepted invitation. */
internal object EmotionalHistory {
    private const val HISTORY_DAYS = 28
    private const val MIN_DAYS = 3
    private const val FRESH_DAYS = 7

    fun careAction(event: CompanionJournalEntity, id: String, now: Long): BondMoment? {
        if (event.petId != id || event.kind != "care" || event.occurredAt !in 1L..now) return null
        return when (event.detail) {
            "PLAY" -> BondMoment.PLAY
            "PET" -> BondMoment.PET
            "FEED" -> BondMoment.FEED
            else -> null
        }
    }

    fun recall(pet: PetType, entries: List<CompanionJournalEntity>, now: Long,
               zone: ZoneId = ZoneId.systemDefault()): SharedMoment? {
        if (!CompanionBond.supports(pet)) return null
        val id = pet.name.lowercase()
        val local = Instant.ofEpochMilli(now).atZone(zone)
        val days = mutableMapOf<BondMoment, MutableSet<Int>>()
        var last: SharedMoment? = null
        var latest = 0L
        for (event in entries) {
            val action = careAction(event, id, now) ?: continue
            val date = Instant.ofEpochMilli(event.occurredAt).atZone(zone)
            val ago = local.toLocalDate().toEpochDay() - date.toLocalDate().toEpochDay()
            if (ago !in 1L..HISTORY_DAYS.toLong()) continue
            if (event.occurredAt > latest) {
                latest = event.occurredAt
                last = SharedMoment(action, ago.toInt())
            }
            if (band(local) == band(date)) days.getOrPut(action) { mutableSetOf() }.add(ago.toInt())
        }
        val candidates = days.filterValues { it.size >= MIN_DAYS && it.min() <= FRESH_DAYS }
        val best = candidates.maxByOrNull { it.value.size } ?: return last
        if (candidates.count { it.value.size == best.value.size } != 1) return last
        return SharedMoment(best.key, best.value.min(), best.value.size)
    }

    private fun band(date: ZonedDateTime): Int = when (date.hour) {
        in 6..11 -> 0
        in 12..16 -> 1
        in 17..21 -> 2
        else -> 3
    }
}
