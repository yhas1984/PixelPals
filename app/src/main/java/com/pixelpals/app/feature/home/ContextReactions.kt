package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.stage.PetStage

/** Transient events only. No care, rewards, notifications or persisted unlock history. */
internal enum class ContextCue { WELCOME, ATTENTION, STROKE, CUDDLE, SETTLE, EVENING, GRATITUDE, REMEMBER, SPECIAL }

internal enum class ContextPose(val clip: String, val dogMoment: BondMoment? = null) {
    LOOK("LOOK", BondMoment.PET), INVITE("INVITE", BondMoment.PLAY), REST("BLINK", BondMoment.CARE),
    WAG("wag", BondMoment.PET), CURIOUS("curious"), BLINK("blink"), GROOM("groom"), YAWN("yawn"),
    GREET("front_social"), GLOW("idle")
}

/** One pending reaction per actor. Visible time drives the gestures, elapsed time expires input. */
internal class ContextReactions private constructor(private val pet: PetType, private val stage: PetStage) {
    private var pending: ContextCue? = null
    private var expiresAt: Long = 0L
    private var earliest: Float = 0f
    private var lastWelcome: Long? = null
    private var lastStroke: Long? = null
    private var lastCuddle: Long? = null
    private var unattended: Float = 0f
    private var eveningShown: Boolean = false
    private var previousNight: Boolean = false
    private var dragX: Float = 0f
    var trailingLeft: Boolean = true
        private set
    var dragSeconds: Float = 0f
        private set
    var active: ContextCue? = null
        private set
    var seconds: Float = 0f
        private set
    var strength: Float = 0f
        private set
    var night: Boolean = false
        private set
    val isCuddling: Boolean get() = active == ContextCue.CUDDLE
    val canRespond: Boolean get() = active == null && pending == null && dragSeconds == 0f
    var response: CareSceneAction? = null
        private set
    var isWagging: Boolean = false
        private set
    var isAnniversary: Boolean = false
        private set

    fun celebrate(moment: SpecialMoment): ContextPose {
        interrupt()
        active = ContextCue.SPECIAL
        isWagging = pet == PetType.CORGI
        isAnniversary = moment.kind == SpecialKind.ANNIVERSARY
        strength = if (isAnniversary) 1f else .68f
        return when (pet) {
            PetType.CORGI -> ContextPose.WAG
            PetType.GINGER -> if (moment.kind == SpecialKind.ANNIVERSARY) ContextPose.CURIOUS else ContextPose.BLINK
            else -> ContextPose.GREET
        }
    }

    fun respond(cue: ContextCue, action: CareSceneAction): ContextPose {
        require(cue == ContextCue.GRATITUDE || cue == ContextCue.REMEMBER)
        val thanks: Boolean = cue == ContextCue.GRATITUDE
        val calm: Boolean = night || action == CareSceneAction.REST
        active = cue
        response = action
        seconds = 0f
        unattended = 0f
        strength = if (thanks) .98f else .53f
        val pose: ContextPose = when (pet) {
            PetType.CORGI -> when {
                calm -> ContextPose.REST
                action == CareSceneAction.PLAY && thanks -> ContextPose.INVITE
                thanks || action == CareSceneAction.PLAY -> ContextPose.WAG
                else -> ContextPose.LOOK
            }
            PetType.GINGER -> when {
                action == CareSceneAction.REST -> ContextPose.YAWN
                calm || action == CareSceneAction.PET -> ContextPose.BLINK
                action == CareSceneAction.PLAY -> ContextPose.CURIOUS
                thanks -> ContextPose.GROOM
                else -> ContextPose.BLINK
            }
            PetType.LUMI -> if (calm || !thanks) ContextPose.GLOW else ContextPose.GREET
            else -> error("Unsupported companion")
        }
        isWagging = pose == ContextPose.WAG
        return pose
    }
    fun hasWelcome(now: Long): Boolean = pending == ContextCue.WELCOME && now < expiresAt

    /** A short approach towards a familiar place, never towards a global pointer. */
    fun destination(current: Float, favorite: Float?): Float? {
        val known: Float? = favorite?.takeIf { it in 0.08f..0.92f }
        val target: Float = when {
            pet == PetType.CORGI && active == ContextCue.WELCOME && !night -> {
                val distance: Float = (known ?: .5f) - current
                current + distance.coerceIn(-.16f, .16f)
            }
            pet == PetType.GINGER && active == ContextCue.EVENING -> {
                val side: Float = known ?: current
                if (side < .5f) .12f else .88f
            }
            else -> return null
        }
        return target.takeIf { kotlin.math.abs(it - current) > .085f }
    }
    val glow: Float get() {
        val base: Float = if (night) .52f else 1f
        val pulse: Float = kotlin.math.sin(seconds.coerceIn(0f, ACCENT) / ACCENT * Math.PI.toFloat())
        return base * when (active) {
            ContextCue.SETTLE, ContextCue.EVENING -> 1f - .55f * pulse
            null -> 1f
            else -> 1f + strength * pulse
        }
    }

    fun interrupt(): Unit {
        pending = null
        isAnniversary = false
        active = null
        response = null
        isWagging = false
        dragSeconds = 0f
        earliest = 0f
        unattended = 0f
        seconds = 0f
    }

    fun leave(): Unit {
        interrupt()
        lastStroke = null
    }

    fun drag(x: Float, delta: Float): Unit {
        if (dragSeconds > 0f && x != dragX) trailingLeft = x > dragX
        dragX = x
        dragSeconds += delta.coerceIn(0f, .1f)
    }

    fun unlocked(now: Long): Unit {
        if (lastWelcome?.let { now - it < WELCOME_COOLDOWN } == true || pending != null || active != null) return
        schedule(ContextCue.WELCOME, now + 6_000L)
    }

    /** A single completed care already has its own pose. A second caress gets a stronger answer. */
    fun stroke(now: Long, direct: Boolean): Boolean {
        val gap: Long? = lastStroke?.let { now - it }
        if (gap != null && gap < 180L) return false
        lastStroke = now
        unattended = 0f
        if (lastCuddle?.let { now - it < 4_000L } == true) return false
        if (gap != null && gap <= 15_000L) schedule(ContextCue.CUDDLE, now + 5_000L)
        else if (direct) schedule(ContextCue.STROKE, now + 3_000L)
        else return false
        return true
    }

    fun afterPlay(now: Long, celebrateFirst: Boolean): Unit {
        leave()
        schedule(ContextCue.SETTLE, now + 12_000L)
        earliest = if (celebrateFirst) 2.2f else .15f
    }

    private fun schedule(cue: ContextCue, deadline: Long): Unit {
        pending = cue
        expiresAt = deadline
        earliest = 0f
    }

    /** The caller arbitrates sleep, focus, care, toys and safe posture boundaries. */
    fun advance(delta: Float, now: Long, hour: Int, available: Boolean, energy: Int, bond: Int,
                personality: LearnedPersonality, ambient: Boolean = true): ContextPose? {
        val dt: Float = delta.coerceIn(0f, .1f)
        night = hour >= 22 || hour < 6
        if (night != previousNight) {
            unattended = 0f
            eveningShown = false
            previousNight = night
        }
        if (energy <= 25) {
            leave()
            return null
        }
        seconds += dt
        if (seconds >= ACCENT) {
            active = null
            isAnniversary = false
            response = null
            isWagging = false
        }
        if (pending != null && now >= expiresAt) pending = null
        earliest -= dt
        if (ambient && active == null) unattended += dt
        if (!available || earliest > 0f) return null
        val cue: ContextCue = pending ?: (if (ambient) ambientCue(personality, bond, energy) else null) ?: return null
        if (cue == ContextCue.WELCOME) lastWelcome = now
        if (cue == ContextCue.CUDDLE) lastCuddle = now
        if (cue == ContextCue.EVENING) eveningShown = true
        pending = null
        active = cue
        seconds = 0f
        unattended = 0f
        strength = (.45f + bond.coerceIn(0, 100) * .003f + energy.coerceIn(0, 100) * .002f +
            personality.affection * .15f + if (stage == PetStage.BABY) .08f else 0f).coerceAtMost(1f)
        return choose(cue, energy, personality.temperament)
    }

    private fun ambientCue(personality: LearnedPersonality, bond: Int, energy: Int): ContextCue? {
        if (night) return if (!eveningShown && unattended >= 12f) ContextCue.EVENING else null
        val delay: Float = if (stage == PetStage.BABY) 55f else 75f
        if (energy < 40 || unattended < (delay - bond.coerceIn(0, 100) * .12f) * personality.invitationDelay()) return null
        return ContextCue.ATTENTION
    }

    private fun choose(cue: ContextCue, energy: Int, temperament: Temperament): ContextPose {
        val quiet: Boolean = night || energy < 50 || temperament == Temperament.CALM
        return when (pet) {
            PetType.CORGI -> when {
                cue == ContextCue.SETTLE || cue == ContextCue.EVENING -> ContextPose.REST
                !quiet && cue == ContextCue.CUDDLE -> ContextPose.WAG
                !quiet && (cue == ContextCue.WELCOME ||
                    cue == ContextCue.ATTENTION && temperament == Temperament.PLAYFUL) -> ContextPose.INVITE
                else -> ContextPose.LOOK
            }
            PetType.GINGER -> when {
                cue == ContextCue.SETTLE -> ContextPose.GROOM
                cue == ContextCue.EVENING -> ContextPose.YAWN
                cue == ContextCue.CUDDLE || cue == ContextCue.STROKE || quiet -> ContextPose.BLINK
                else -> ContextPose.CURIOUS
            }
            PetType.LUMI -> if (cue == ContextCue.SETTLE || cue == ContextCue.EVENING ||
                cue == ContextCue.ATTENTION || quiet) ContextPose.GLOW else ContextPose.GREET
            else -> error("Unsupported companion")
        }
    }

    companion object {
        const val ACCENT: Float = 2.4f
        private const val WELCOME_COOLDOWN: Long = 90_000L
        fun create(pet: PetType, stage: PetStage): ContextReactions? =
            if (CompanionBond.supports(pet)) ContextReactions(pet, stage) else null
    }
}
