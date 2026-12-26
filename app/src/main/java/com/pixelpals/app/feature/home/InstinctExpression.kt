package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.BloopIllusionist
import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.IdleActivity
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.status.CareAction
import com.pixelpals.app.status.PetMood
import com.pixelpals.app.status.PetStatusSnapshot

/** A short, planted response from the species' own motion atlas. Both views use the same poses. */
internal class InstinctExpression(
    private val pet: PetType, stage: PetStage, val effect: EmotionalEffect, reply: Boolean = false,
) {
    private val excited: Boolean = effect.emotion == CompanionEmotion.EXCITED && effect.strength >= .4f
    val continuesToPlay: Boolean = excited && !reply
    private val cue = if (effect.emotion == CompanionEmotion.EXCITED && !excited)
        CompanionEmotion.SERENE else effect.emotion

    private val baby = stage == PetStage.BABY
    private val poses = when (pet) {
        PetType.MOKI -> when (cue) {
            CompanionEmotion.SERENE -> intArrayOf(0, 1, 1, 0)
            CompanionEmotion.CLOSE -> intArrayOf(0, 16, 16, 0)
            CompanionEmotion.CURIOUS -> intArrayOf(1, 2, 0, 3, 1)
            CompanionEmotion.EXCITED -> intArrayOf(2, 3, 1)
        }
        PetType.TARO -> when (cue) {
            CompanionEmotion.SERENE -> intArrayOf(0, 1, 2, 1, 0)
            CompanionEmotion.CLOSE -> intArrayOf(24, 25, 25, 24)
            CompanionEmotion.CURIOUS -> intArrayOf(36, 37, 38, 39)
            CompanionEmotion.EXCITED -> intArrayOf(24, 26, 26, 24)
        }
        PetType.PATITO -> when (cue) {
            CompanionEmotion.SERENE -> intArrayOf(8, 7, 7, 8)
            CompanionEmotion.CLOSE -> intArrayOf(8, 6, 6, 7, 8)
            CompanionEmotion.CURIOUS -> intArrayOf(8, 11, 12, 8)
            CompanionEmotion.EXCITED -> intArrayOf(8, 6, 8)
        }
        PetType.BLOOP -> when (cue) {
            // Baby frame 4 is the downcast peek. Keep it for exploration, away from thanks.
            CompanionEmotion.SERENE -> if (baby || BloopIllusionist.selected(pet)) intArrayOf(0, 1, 0) else intArrayOf(0, 5, 0)
            CompanionEmotion.CLOSE -> if (baby) intArrayOf(0, 5, 5, 0) else intArrayOf(0, 5, 5, 3, 0)
            CompanionEmotion.CURIOUS -> if (baby) intArrayOf(0, 1, 4, 1, 0) else intArrayOf(1, 0, 1, 2, 0)
            CompanionEmotion.EXCITED -> if (baby) intArrayOf(1, 3, 1) else intArrayOf(1, 2, 3)
        }
        PetType.ANGEL -> when (cue) {
            CompanionEmotion.SERENE -> if (baby) intArrayOf(2, 10, 0) else intArrayOf(0, 10, 10, 0)
            CompanionEmotion.CLOSE -> if (baby) intArrayOf(1, 12, 12, 0) else intArrayOf(10, 9, 9, 15, 0)
            CompanionEmotion.CURIOUS -> if (baby) intArrayOf(0, 1, 8, 12, 0) else intArrayOf(1, 8, 8, 15, 0)
            CompanionEmotion.EXCITED -> if (baby) intArrayOf(1, 2, 1) else intArrayOf(1, 15, 8)
        }
        PetType.DIABLILLO -> when (cue) {
            CompanionEmotion.SERENE -> if (baby) intArrayOf(1, 0, 0) else intArrayOf(1, 0, 9, 0)
            CompanionEmotion.CLOSE -> if (baby) intArrayOf(0, 9, 0, 9, 0) else intArrayOf(1, 9, 9, 0)
            CompanionEmotion.CURIOUS -> if (baby) intArrayOf(0, 7, 0, 7, 0) else intArrayOf(1, 7, 7, 9, 0)
            CompanionEmotion.EXCITED -> if (baby) intArrayOf(1, 7, 9) else intArrayOf(0, 1, 7)
        }
        else -> error("No instinct poses for $pet")
    }

    private val step = if (effect.special != null) {
        (if (baby) 2.6f else 2.25f) / poses.size
    } else when (cue) {
        CompanionEmotion.SERENE -> .54f
        CompanionEmotion.CLOSE -> .30f + effect.strength * .12f
        CompanionEmotion.CURIOUS -> .38f
        CompanionEmotion.EXCITED -> .31f - effect.strength * .13f
    } * (if (baby) 1.12f else 1f)
    private var seconds = 0f
    val progress: Float get() = (seconds / (step * poses.size)).coerceIn(0f, 1f)
    val frame: Int get() = poses[(seconds / step).toInt().coerceAtMost(poses.lastIndex)]

    val facesLeft: Boolean get() = FlightGesture.facesLeft(pet, frame)

    fun advance(dt: Float): Boolean {
        seconds += dt.coerceIn(0f, .1f)
        return seconds < step * poses.size
    }

    companion object {
        /** Borrow native poses without writing an encounter or triggering another game. */
        fun idleEffect(activity: IdleActivity): EmotionalEffect? = when (activity) {
            IdleActivity.OUTING -> null
            IdleActivity.LOOK -> EmotionalEffect(CompanionEmotion.CURIOUS, .65f)
            IdleActivity.RELAX -> EmotionalEffect(CompanionEmotion.SERENE, .65f)
            IdleActivity.CONNECT -> EmotionalEffect(CompanionEmotion.CLOSE, .65f)
        }

        fun eligible(pet: PetType, status: PetStatusSnapshot): Boolean =
            status.petId.equals(pet.name, ignoreCase = true) && status.condition == PetCondition.HEALTHY &&
                status.energy >= 45 && status.hunger >= 35 && status.hygiene >= 40 &&
                status.mood != PetMood.HUNGRY && status.mood != PetMood.DIRTY && status.mood != PetMood.SLEEPY &&
                (status.dominantSuggestion == CareAction.PLAY || status.dominantSuggestion == CareAction.CHECK_IN)
    }
}
