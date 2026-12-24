package com.pixelpals.app.core.motion

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage

/** Only for free time between chapters. These choices do not create or consume memories. */
internal enum class IdleActivity { OUTING, LOOK, RELAX, CONNECT }

internal class IdleActivities(private val pet: PetType, private val random: PetRandom) {
    var learned: IdleActivity? = null
    private val recent = ArrayDeque<IdleActivity>(5)
    private val favorite = when (pet) {
        PetType.MOKI, PetType.DIABLILLO, PetType.TELA -> IdleActivity.LOOK
        PetType.TARO, PetType.ANGEL, PetType.MENTA -> IdleActivity.RELAX
        else -> IdleActivity.CONNECT
    }

    // A tired flyer already has a dedicated gentle flight.
    fun canVary(energy: Int): Boolean = !FlightGesture.supports(pet) || energy >= FlightGesture.GENTLE_ENERGY

    /** Keep the signature at least once in four lively turns and avoid repeating a three-step loop. */
    fun choose(stage: PetStage, energy: Int): IdleActivity {
        val energetic = energy >= PauseGesture.STORY_ENERGY
        if (energetic && (recent.isEmpty() || IdleActivity.OUTING !in recent.takeLast(3))) {
            return IdleActivity.OUTING
        }
        val lastTwo = recent.takeLast(2)
        val available = IdleActivity.entries.filter {
            it !in lastTwo && (energetic || it != IdleActivity.OUTING)
        }
        if (recent.size == 5) available.firstOrNull { it !in recent }?.let { return it }

        val bonus = if (favorite in available) 3 else 0
        var ticket = random.nextFloat() * (available.sumOf { weight(it, stage) } + bonus)
        for (activity in available) {
            ticket -= weight(activity, stage)
            if (ticket < 0f) return activity
        }
        return if (bonus > 0) favorite else available.last()
    }

    /** Commit only when a host actually starts the selected activity. */
    fun started(activity: IdleActivity) {
        if (recent.size == 5) recent.removeFirst()
        recent.addLast(activity)
    }

    private fun weight(activity: IdleActivity, stage: PetStage): Int =
        (if (activity == learned) 4 else 0) + baseWeight(activity, stage)

    private fun baseWeight(activity: IdleActivity, stage: PetStage): Int = when (activity) {
        IdleActivity.OUTING -> if (stage == PetStage.BABY) 3 else 5
        IdleActivity.LOOK -> if (stage == PetStage.BABY) 2 else 3
        IdleActivity.CONNECT -> if (stage == PetStage.BABY) 3 else 1
        IdleActivity.RELAX -> 2
    }
}
