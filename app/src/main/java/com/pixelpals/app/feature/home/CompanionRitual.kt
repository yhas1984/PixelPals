package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.rest.PetRestSchedule

/** Only a winning, recent pattern can become a ritual. Times always follow the local schedule. */
internal enum class CompanionRitual {
    BALL, CORNER, GOODNIGHT, LOOKOUT, PINWHEEL, ROUND_TRIP, HEART_BUBBLE, STAR_ARCH, FIREWORK,
    SNOW_FRIEND, MINT_BLOOM, SILK_STAR;

    companion object {
        const val MIN_SCORE = 27
        const val FAREWELL_MS = 2400L

        fun farewellLight(progress: Float?): Float = if (progress == null) 1f
            else 1f - .78f * kotlin.math.sin(kotlin.math.PI.toFloat() * progress)

        fun match(pet: PetType, habit: SharedHabit, minute: Int, rest: PetRestSchedule): CompanionRitual? {
            if (rest.shouldRest(minute, false)) return null
            return when (pet) {
                PetType.CORGI -> BALL.takeIf { habit.action == CareSceneAction.PLAY && minute in 14 * 60 until 20 * 60 }
                PetType.GINGER -> CORNER.takeIf { habit.action == CareSceneAction.PET }
                PetType.MOKI -> LOOKOUT.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.TARO -> PINWHEEL.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.PATITO -> ROUND_TRIP.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.BLOOP -> HEART_BUBBLE.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.ANGEL -> STAR_ARCH.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.DIABLILLO -> FIREWORK.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.LUMI -> GOODNIGHT.takeIf {
                    rest.enabled && rest.startMinute != rest.endMinute &&
                        (habit.action == CareSceneAction.REST || habit.action == CareSceneAction.PET) &&
                        (rest.startMinute - minute + 1440) % 1440 in 1..90
                }
                PetType.YUKI -> SNOW_FRIEND.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.MENTA -> MINT_BLOOM.takeIf { habit.action == CareSceneAction.PLAY }
                PetType.TELA -> SILK_STAR.takeIf { habit.action == CareSceneAction.PLAY }
            }
        }
    }
}

/** Positions are local to the current host. A first visit to a new corner is exploratory. */
internal data class RitualCorner(val position: Float?, val exploring: Boolean = false)
