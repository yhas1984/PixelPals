package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.SpecialKind
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.status.PetStatusSnapshot
import java.time.Instant
import java.time.ZoneId

internal data class SpecialMoment(val kind: SpecialKind, val days: Int = 0, val gameDay: Long = 0L)

/** Day numbers use the local calendar. No streak is lost and no day needs to be completed. */
internal data class MomentHistory(
    val today: Long,
    val adoption: Long,
    val previous: Long?,
    val lastGameOffered: Long?,
    val playDays: Set<Long>,
) {
    fun choose(bond: Int, personality: LearnedPersonality, energy: Int): SpecialMoment? {
        val age: Long = today - adoption
        if (age < 1L || previous != null && previous >= today) return null
        if (age == 7L || age == 30L || age == 90L || age == 180L || age % 365L == 0L) {
            return SpecialMoment(SpecialKind.ANNIVERSARY, days = age.toInt())
        }
        val games: Set<Long> = playDays.filterTo(mutableSetOf()) { it in maxOf(adoption, today - 28)..today }
        val last: Long? = games.maxOrNull()
        if (energy >= 50 && last != null && games.size >= 2 && today - last in 4L..14L &&
            (lastGameOffered == null || lastGameOffered < last)) {
            return SpecialMoment(SpecialKind.REDISCOVER, gameDay = last)
        }
        if (bond < 12 && !personality.established) return null
        val interval: Long = when (personality.temperament) {
            Temperament.AFFECTIONATE -> 2L
            Temperament.CALM -> 4L
            else -> 3L
        }
        if (previous != null && today - previous < interval) return null
        return SpecialMoment(SpecialKind.AFFECTION)
    }
}

/** Decisions and claims are synchronous on the main thread shared by both hosts. */
internal class SpecialMoments(private val store: SharedPreferences, private val pet: PetType) {
    private val lastKey: String = "special_${pet.name}_time"
    private val gameKey: String = "special_${pet.name}_game"
    private val id: String = pet.name.lowercase()

    fun choose(home: CompanionHomeEntity?, visit: CompanionMemory, now: Long, status: PetStatusSnapshot): SpecialMoment? {
        if (home == null || home.petId != id || visit.pet != pet || status.petId != id ||
            home.adoptedAt !in 1L..now || visit.greetingDue) return null
        val zone: ZoneId = ZoneId.systemDefault()
        val local = Instant.ofEpochMilli(now).atZone(zone)
        if (local.hour !in 7..21) return null
        val last: Long = store.getLong(lastKey, 0L)
        if (last > 0L && now - last < MINIMUM_GAP) return null
        val habits = SharedHabits(store, pet)
        val encounter: Long = habits.lastEncounter()
        if (encounter > 0L && now - encounter in 0 until SharedFeeling.LIFETIME) return null
        val today: Long = local.toLocalDate().toEpochDay()
        val games: MutableSet<Long> = habits.playDays(today)
        for (event: CompanionJournalEntity in visit.history) {
            if (EmotionalHistory.careAction(event, id, now) == BondMoment.PLAY) games.add(day(event.occurredAt, zone))
        }
        return MomentHistory(today, day(home.adoptedAt, zone), last.takeIf { it in 1L..now }?.let { day(it, zone) },
            store.getLong(gameKey, Long.MIN_VALUE).takeUnless { it == Long.MIN_VALUE }, games)
            .choose(status.bond, visit.personality, status.energy)
    }

    private fun day(time: Long, zone: ZoneId): Long = Instant.ofEpochMilli(time).atZone(zone).toLocalDate().toEpochDay()

    fun clear(editor: SharedPreferences.Editor) {
        editor.remove(lastKey).remove(gameKey)
    }

    fun markShown(moment: SpecialMoment, now: Long): Unit {
        val edit: SharedPreferences.Editor = store.edit().putLong(lastKey, now)
        if (moment.kind == SpecialKind.REDISCOVER) edit.putLong(gameKey, moment.gameDay)
        edit.apply()
    }

    private companion object {
        const val MINIMUM_GAP: Long = 18 * 3_600_000L
    }
}
