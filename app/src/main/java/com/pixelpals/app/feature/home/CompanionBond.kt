package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.runtime.PetBondStage
import com.pixelpals.app.core.review.BondMilestones
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.status.BondJourney

/** Read only the counters already learned by this pet. A close race has no clear preference. */
internal object CompanionBond {
    private const val MIN_INTERACTIONS = 3
    private const val MIN_LEAD = 2

    fun habit(pet: PetType, home: CompanionHomeEntity?, bond: Int): BondMoment? {
        if (home == null || home.petId != pet.name.lowercase() || !supports(pet) ||
            PetBondStage.fromBond(bond) == PetBondStage.NEW) return null
        val affection = home.touchCount.coerceAtLeast(0)
        val play = home.playCount.coerceAtLeast(0)
        val food = home.feedCount.coerceAtLeast(0)
        if (maxOf(affection, play, food) < MIN_INTERACTIONS) return null
        return when {
            affection - maxOf(play, food) >= MIN_LEAD -> BondMoment.PET
            play - maxOf(affection, food) >= MIN_LEAD -> BondMoment.PLAY
            food - maxOf(affection, play) >= MIN_LEAD -> BondMoment.FEED
            else -> null
        }
    }

    fun supports(pet: PetType): Boolean = pet == PetType.CORGI || pet == PetType.GINGER || pet == PetType.LUMI

    fun newStage(pet: PetType, before: Int, after: Int): Int? =
        if (supports(pet) && BondMilestones.crossed(before, after)) BondJourney.stageResource(after) else null
}

/** Count eligible idle pauses only. A greeting or a real care result takes precedence. */
internal class FamiliarGesture {
    private var pauses = 0
    private var previous: BondMoment? = null
    private var lastType = Temperament.DEVELOPING
    private var varietyIndex = 0

    /** Keep natural species gestures between learned ones. Explicit care always goes first. */
    fun nextFor(personality: LearnedPersonality, habit: BondMoment?, bond: Int, energy: Int): BondMoment? {
        val type = personality.temperament
        val changed = type != lastType
        if (changed) {
            lastType = type
            pauses = 0
            varietyIndex = 0
            previous = null
        }
        if (!personality.established) return next(habit, bond)
        val interval = if (personality.strength >= 1f || bond >= 70) 2 else 3
        pauses++
        if (!changed && pauses < interval) return null
        pauses = 0
        val gesture = type.gesture ?: when (varietyIndex++ % 3) {
            0 -> BondMoment.PET
            1 -> BondMoment.PLAY
            else -> BondMoment.FEED
        }
        return if (gesture == BondMoment.PLAY && energy < 50) BondMoment.PET else gesture
    }

    fun next(habit: BondMoment?, bond: Int): BondMoment? {
        val interval = when (PetBondStage.fromBond(bond)) {
            PetBondStage.SOULMATE -> 2
            PetBondStage.TRUSTED -> 3
            else -> 0
        }
        if (habit != previous || interval == 0) pauses = 0
        previous = habit
        if (habit == null || interval == 0) return null
        pauses++
        if (pauses < interval) return null
        pauses = 0
        return habit
    }
}
