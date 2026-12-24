package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.IdleActivity
import com.pixelpals.app.database.CompanionJournalEntity
import java.time.Instant
import java.time.ZoneId

/** A changeable tendency, independent of the species, growth stage and reward system. */
internal enum class Temperament(val gesture: BondMoment?) {
    DEVELOPING(null), PLAYFUL(BondMoment.PLAY), AFFECTIONATE(BondMoment.PET),
    CALM(BondMoment.FEED), VERSATILE(null)
}

internal data class LearnedPersonality(
    val temperament: Temperament,
    val days: Int,
    val play: Float,
    val affection: Float,
    val calm: Float,
) {
    val preferredActivity: IdleActivity? get() = when (temperament) {
        Temperament.PLAYFUL -> IdleActivity.OUTING
        Temperament.AFFECTIONATE -> IdleActivity.CONNECT
        Temperament.CALM -> IdleActivity.RELAX
        else -> null
    }
    val established: Boolean get() = temperament != Temperament.DEVELOPING
    val strength: Float get() = if (established) (days / 7f).coerceAtMost(1f) else 0f

    /** Recent experiences gradually replace the lifetime totals, even when those are saturated. */
    fun movement(base: CompanionTraits): CompanionTraits {
        if (!established) return base
        val pace = 1f + .14f * play - .04f * affection - .12f * calm
        val initiative = 1f + strength * (.08f * play + .04f * affection - .12f * calm)
        return CompanionTraits(blend(base.tempo, pace).coerceIn(.85f, 1.15f),
            (base.initiative * initiative).coerceIn(.7f, 1.3f))
    }

    fun toyInterest(base: Float): Float = blend(base, play)
    fun curiosity(base: Float): Float = (base + strength * (.18f * play - .16f * calm)).coerceIn(0f, 1f)
    fun invitationDelay(): Float = 1f + strength * (.65f * calm - .15f * play)

    fun returnGesture(habit: BondMoment?, energy: Int): BondMoment {
        val preferred = if (established) temperament.gesture else habit
        if (energy < 50 && (preferred == null || preferred == BondMoment.PLAY)) return BondMoment.PET
        return preferred ?: BondMoment.RETURN
    }

    private fun blend(base: Float, target: Float): Float = base + (target - base) * strength

    companion object {
        const val MIN_DAYS = 3
        const val WINDOW = 14
        private const val RECENT_DAYS = 5
        private const val LEAD = .15f
        val initial = LearnedPersonality(Temperament.DEVELOPING, 0, 0f, 0f, 0f)

        /** Each active local day casts one vote, divided among its distinct kinds of care.
         * Use active days so a break never erases a pet's character. */
        fun derive(pet: PetType, history: List<CompanionJournalEntity>, now: Long,
                   zone: ZoneId = ZoneId.systemDefault()): LearnedPersonality {
            if (history.isEmpty()) return initial
            val id = pet.name.lowercase()
            val days = sortedMapOf<Long, MutableSet<BondMoment>>(reverseOrder())
            for (event in history) {
                val action = EmotionalHistory.careAction(event, id, now) ?: continue
                val date = Instant.ofEpochMilli(event.occurredAt).atZone(zone).toLocalDate().toEpochDay()
                days.getOrPut(date) { mutableSetOf() }.add(action)
            }
            val window = days.values.take(WINDOW)
            if (window.size < MIN_DAYS) return initial.copy(days = window.size)
            val scores = mutableMapOf<BondMoment, Int>()
            // Six units divide exactly across one, two or three different actions.
            for ((index, actions) in window.withIndex()) {
                val units = (if (index < RECENT_DAYS) 12 else 6) / actions.size
                for (action in actions) scores[action] = scores.getOrDefault(action, 0) + units
            }
            val total = scores.values.sum().toFloat()
            val play = scores.getOrDefault(BondMoment.PLAY, 0) / total
            val touch = scores.getOrDefault(BondMoment.PET, 0) / total
            val food = scores.getOrDefault(BondMoment.FEED, 0) / total
            val type = when {
                play - maxOf(touch, food) >= LEAD -> Temperament.PLAYFUL
                touch - maxOf(play, food) >= LEAD -> Temperament.AFFECTIONATE
                food - maxOf(play, touch) >= LEAD -> Temperament.CALM
                else -> Temperament.VERSATILE
            }
            return LearnedPersonality(type, window.size, play, touch, food)
        }
    }
}
