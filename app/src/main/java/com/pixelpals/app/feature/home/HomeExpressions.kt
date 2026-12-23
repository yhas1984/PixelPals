package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.core.motion.CorgiTemperament
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.stage.PetStage

/** One-shot gestures use visible scene time. They never own movement, care or sleep. */
internal class HomeExpressions(
    private val pet: PetType,
    stage: PetStage,
    private val random: PetRandom,
    private val durationOf: (String) -> Float,
) {
    private val corgi: CorgiTemperament = CorgiTemperament(stage, random)
    private val isBaby: Boolean = stage == PetStage.BABY
    private var cooldown: Float = if (pet == PetType.LUMI) 4.5f else .45f
    private var duration: Float = 0f
    private var gingerIndex: Int = 0
    private val familiar = FamiliarGesture()
    private var pending: BondMoment? = null
    private var routineClip: String? = null
    private var pendingSeconds: Float = 0f
    var clip: String? = null
        private set
    var seconds: Float = 0f
        private set

    fun request(reaction: BondMoment): Unit {
        routineClip = null
        pending = reaction
        pendingSeconds = MAX_WAIT_SECONDS
    }

    fun cancel(): Unit {
        routineClip = null
        pending = null
        clip = null
        seconds = 0f
    }

    fun canInvite(motion: CompanionMotion): Boolean =
        pending == null && routineClip == null && clip == null && isPlanted(motion)

    fun requestInspection() {
        routineClip = when (pet) {
            PetType.CORGI -> "SNIFF"
            PetType.GINGER -> "curious"
            else -> "meal_glow"
        }
    }

    fun requestContext(pose: ContextPose): Unit {
        routineClip = pose.clip
    }

    fun canStroke(motion: CompanionMotion): Boolean =
        pending == null && routineClip == null && clip != "magic" && isPlanted(motion)

    private fun isPlanted(motion: CompanionMotion): Boolean =
        (motion.activity == CompanionActivity.GREET || motion.activity == CompanionActivity.OBSERVE) &&
            !motion.isTurning && motion.speed <= 0f && motion.gingerPostureTransition == null &&
            motion.gingerPostureEndpoint == null && (pet != PetType.GINGER || motion.gingerIsSeated)

    /** True only while a planted gesture owns the current pose. */
    fun advance(delta: Float, motion: CompanionMotion, bond: Int, home: CompanionHomeEntity? = null,
                personality: LearnedPersonality = LearnedPersonality.initial, energy: Int = motion.context.energy,
                allowAmbient: Boolean = true): Boolean {
        if (motion.activity == CompanionActivity.REST || motion.activity == CompanionActivity.WAKE ||
            motion.activity == CompanionActivity.APPROACH_BED) {
            cancel()
            return false
        }
        val step: Float = delta.coerceIn(0f, .1f)
        if (clip != null) {
            seconds += step
            if (seconds < duration) return true
            clip = null
        }
        cooldown -= step
        pendingSeconds -= step
        if (pendingSeconds <= 0f) pending = null
        if (pending == null && routineClip == null &&
            (!allowAmbient || cooldown > 0f || pet == PetType.LUMI && energy < 50)) return false
        if (!isPlanted(motion)) return false
        val next = routineClip ?: chooseClip(bond, energy, pending ?:
            familiar.nextFor(personality, CompanionBond.habit(pet, home, bond), bond, energy))
        routineClip = null
        pending = null
        cooldown = nextDelay()
        duration = durationOf(next)
        if (duration <= 0f) return false
        clip = next
        seconds = 0f
        return true
    }

    private fun chooseClip(bond: Int, energy: Int, reaction: BondMoment?): String = when (pet) {
        PetType.CORGI -> (reaction?.corgiPose(corgi) ?: corgi.nextExpression(bond)).name
        PetType.GINGER -> reaction?.gingerClip ?: chooseGingerClip(energy)
        PetType.LUMI -> reaction?.lumiClip ?: "magic"
        else -> error("No expression pack for $pet")
    }

    private fun chooseGingerClip(energy: Int): String {
        repeat(GINGER_IDLE.size) {
            val index: Int = gingerIndex
            gingerIndex = (index + 1) % GINGER_IDLE.size
            val name: String = if (index == 1 && energy <= 50) "yawn" else GINGER_IDLE[index]
            if (durationOf(name) > 0f) return name
        }
        return "groom"
    }

    private fun nextDelay(): Float {
        val minimum: Float = when (pet) {
            PetType.CORGI -> if (isBaby) 4f else 6f
            PetType.GINGER -> if (isBaby) 7f else 10f
            else -> if (isBaby) 8f else 10f
        }
        return minimum + random.nextFloat() * 4f
    }

    companion object {
        private const val MAX_WAIT_SECONDS: Float = 6f
        private val GINGER_IDLE: List<String> = listOf("curious", "tail", "groom", "ear", "yawn", "blink")
        fun supports(pet: PetType): Boolean = CompanionBond.supports(pet)
    }
}
