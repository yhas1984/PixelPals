package com.pixelpals.app.feature.home

import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.DefaultPetRandom
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.stage.PetStage
import java.time.LocalTime
import kotlin.math.abs

/** Visual steps only. A host consumes a step at the end of a pose, never mid-stride. */
internal enum class RoutineStep { WALK, INSPECT, PLAY, CONNECT, SETTLE }

internal class DailyRoutine(
    private val pet: PetType,
    private val stage: PetStage,
    private val random: PetRandom = DefaultPetRandom(),
    private val hour: () -> Int = { LocalTime.now().hour },
    private val ritual: () -> BondMoment? = { null },
) {
    private enum class Outing(vararg val steps: RoutineStep) {
        STROLL(RoutineStep.WALK, RoutineStep.CONNECT),
        DISCOVER(RoutineStep.WALK, RoutineStep.INSPECT, RoutineStep.CONNECT),
        GAME(RoutineStep.INSPECT, RoutineStep.PLAY, RoutineStep.SETTLE),
        TOGETHER(RoutineStep.CONNECT, RoutineStep.PLAY, RoutineStep.SETTLE),
        RETURN(RoutineStep.INSPECT, RoutineStep.WALK, RoutineStep.CONNECT),
        COMPANY(RoutineStep.CONNECT, RoutineStep.INSPECT, RoutineStep.SETTLE),
        FETCH(RoutineStep.WALK, RoutineStep.PLAY, RoutineStep.CONNECT),
        POUNCE(RoutineStep.PLAY, RoutineStep.CONNECT, RoutineStep.SETTLE),
        VISIT(RoutineStep.WALK, RoutineStep.CONNECT, RoutineStep.SETTLE),
        QUIET(RoutineStep.WALK, RoutineStep.INSPECT, RoutineStep.SETTLE),
        FOLLOW(RoutineStep.CONNECT, RoutineStep.WALK, RoutineStep.INSPECT),
        LIGHTS(RoutineStep.WALK, RoutineStep.PLAY, RoutineStep.INSPECT)
    }

    private var previous: Outing? = null
    private var penultimate: Outing? = null
    private var closingSeconds: Float = 0f
    private var plan: Outing? = null
    private var index = 0
    private var wait = 7f + random.nextFloat() * 4f
    private var age = 0f
    private var energy = 0
    private var personality = LearnedPersonality.initial
    private var enabled = false
    private var anchor: Float = Float.NaN
    private var stationarySeconds: Float = 0f
    private var plansUntilStroll = 0
    private val strollDue: Boolean get() = pet == PetType.LUMI && plansUntilStroll == 0 && !blocksAmbient && !isQuietTime &&
        energy >= 50 && stationarySeconds >= if (stage == PetStage.BABY) 16f else 20f
    internal var hasSurroundings: Boolean = false
    internal var sharedHabit: () -> SharedHabit? = { null }
    internal var growth: () -> EmotionalGrowth? = { null }
    internal var claimEmotion: (allowPlay: Boolean) -> EmotionalEffect? = { null }
    internal var currentEmotion: EmotionalEffect? = null
        private set
    internal val answeringToy: Boolean get() = plan == Outing.FETCH || plan == Outing.POUNCE
    private var onPlayed: (() -> Unit)? = null

    /** Explicit desktop play stays in the existing movement controller and never starts paid care. */
    fun answerToy(position: Float, facingLeft: Boolean, completed: () -> Unit) {
        require(pet == PetType.CORGI || pet == PetType.GINGER)
        interrupt()
        start(if (pet == PetType.CORGI) Outing.FETCH else Outing.POUNCE)
        val distance = if (stage == PetStage.BABY) .14f else .24f
        val direction = if (facingLeft) -1f else 1f
        val target = position + direction * distance
        destination = (if (target in 0f..1f) target else position - direction * distance).coerceIn(0f, 1f)
        onPlayed = completed
    }
    private var profile: EmotionalGrowth? = null
    private var lastHabit: CareSceneAction? = null
    internal val isQuietTime: Boolean get() = lastHabit == CareSceneAction.REST || lastHabit == CareSceneAction.FEED
    private var firstDiscovery: Boolean = true
    internal var inspectionTime: Float = 0f
        private set
    internal val discovering: Boolean get() = plan == Outing.DISCOVER
    internal val showingDiscovery: Boolean get() = inspectionTime > 0f && inspectionTime < 2.64f

    /** A deliberate visit waits for a safe pose just like an autonomous outing. */
    internal fun requestDiscovery(): Unit {
        if (!CompanionBond.supports(pet)) return
        currentEmotion = null
        start(Outing.DISCOVER)
        current = null
    }

    private fun start(choice: Outing): Unit {
        if (choice == Outing.STROLL) {
            plansUntilStroll = 2
        } else {
            if (plansUntilStroll > 0) plansUntilStroll--
            penultimate = previous
            previous = choice
        }
        closingSeconds = 0f
        plan = choice
        if (choice == Outing.DISCOVER) firstDiscovery = false
        index = 0
        age = 0f
        inspectionTime = 0f
    }
    var destination = .5f
        private set
    var current: RoutineStep? = null
        private set
    val busy: Boolean get() = plan != null
    /** The last step has been handed off, but its pose can still be on screen. */
    val blocksAmbient: Boolean get() = busy || closingSeconds > 0f || showingDiscovery
    val ready: Boolean get() = enabled && (busy || wait <= 0f || strollDue)

    /** Measure actual travel across the available width. Magic and idle frames can change in place. */
    fun trackPosition(delta: Float, position: Float, resting: Boolean): Unit {
        if (pet != PetType.LUMI) return
        if (resting || !anchor.isFinite() || abs(position - anchor) >= .04f) {
            anchor = position
            stationarySeconds = 0f
        } else stationarySeconds += delta.coerceIn(0f, .1f)
    }

    /** Time comes exclusively from visible frames. No alarms, work requests or simulated care. */
    fun advance(delta: Float, allowed: Boolean, energy: Int, personality: LearnedPersonality) {
        if (!allowed || energy < 35 || !CompanionBond.supports(pet)) {
            interrupt()
            return
        }
        enabled = true
        this.energy = energy
        this.personality = personality
        val dt = delta.coerceIn(0f, .1f)
        if (discovering && current == RoutineStep.INSPECT || showingDiscovery) inspectionTime += dt
        if (busy) {
            age += dt
            val energetic: Boolean = plan == Outing.STROLL || plan?.steps?.contains(RoutineStep.PLAY) == true
            if (age >= 32f || energy < 50 && energetic) interrupt()
        } else {
            wait = (wait - dt).coerceAtLeast(0f)
            if (closingSeconds > 0f) {
                closingSeconds -= dt
                if (closingSeconds <= 0f) {
                    current = null
                    currentEmotion = null
                }
            }
        }
    }

    fun interrupt() {
        onPlayed = null
        currentEmotion = null
        enabled = false
        plan = null
        current = null
        closingSeconds = 0f
        inspectionTime = 0f
        wait = maxOf(wait, 6f)
    }

    /** Normalized positions allow a learned spot to survive screen size changes. */
    fun next(position: Float, favorite: Float?): RoutineStep? {
        if (!enabled) return null
        if (strollDue && wait > 0f) {
            stationarySeconds = 0f
            if (sharedHabit()?.action in QUIET_ACTIONS) return null
            val reach: Float = if (stage == PetStage.BABY) .16f else .24f
            val distance: Float = reach + random.nextFloat() * .08f
            destination = (position + if (position < .5f) distance else -distance).coerceIn(.08f, .92f)
            start(Outing.STROLL)
        }
        if (plan == null) {
            if (wait > 0f) return null
            profile = growth()?.takeIf { it.stage == stage }
            val choice: Outing = chooseOuting()
            start(choice)
            val familiar = favorite?.takeIf { it in 0.08f..0.92f }
            destination = if (familiar != null && abs(position - familiar) > .12f &&
                (choice == Outing.VISIT || choice == Outing.QUIET || choice == Outing.RETURN ||
                    random.nextFloat() < .55f)) familiar
            else {
                val reach: Float = profile?.let { .16f + .27f * it.independence }
                    ?: if (stage == PetStage.BABY) .20f else .43f
                val distance = .18f + random.nextFloat() * reach
                (position + if (position < .5f) distance else -distance).coerceIn(.08f, .92f)
            }
            currentEmotion?.let { effect ->
                val scale = when (effect.emotion) {
                    CompanionEmotion.SERENE -> 1f - .55f * effect.strength
                    CompanionEmotion.CLOSE -> 1f - .25f * effect.strength
                    else -> 1f + .15f * effect.strength
                }
                val reach = (if (stage == PetStage.BABY) .26f else .46f) * scale
                destination = (position + (destination - position).coerceIn(-reach, reach)).coerceIn(.08f, .92f)
            }
        }
        val outing = plan ?: return null
        val step = outing.steps[index++]
        if (current == RoutineStep.PLAY && step == RoutineStep.CONNECT) {
            val completed = onPlayed
            onPlayed = null
            completed?.invoke()
        }
        current = step
        if (index == outing.steps.size) {
            plan = null
            // Corgi and Lumi settle for 3.2 s. Shorter looks and inspections finish sooner.
            closingSeconds = if (step == RoutineStep.SETTLE) 3.6f else 2.4f
            if (outing != Outing.STROLL) {
                wait = (24f + random.nextFloat() * 22f) * personality.invitationDelay() *
                    (profile?.outingSpacing ?: 1f)
            }
        }
        return step
    }

    private fun chooseOuting(): Outing {
        val action: CareSceneAction? = sharedHabit()?.action
        val first: Boolean = action != lastHabit
        lastHabit = action
        if (energy < 50 || isQuietTime) {
            if (previous == null) return Outing.QUIET
            val calm = listOf(Outing.QUIET, Outing.VISIT, Outing.COMPANY, Outing.RETURN)
                .filter { it != previous && it != penultimate }
            return calm[random.nextInt(0, calm.size)]
        }
        if (first && action == CareSceneAction.PLAY && previous != Outing.GAME && previous != Outing.TOGETHER) {
            return if (profile?.stage == PetStage.BABY) Outing.TOGETHER else Outing.GAME
        }
        if (first && action == CareSceneAction.PET && previous != Outing.VISIT) return Outing.VISIT
        val allowPlay: Boolean = previous?.steps?.contains(RoutineStep.PLAY) != true
        currentEmotion = claimEmotion(allowPlay)
        currentEmotion?.let { return emotionalOuting(it) }
        if (hasSurroundings && firstDiscovery) return Outing.DISCOVER
        return choose(hour(), when (action) {
            CareSceneAction.PLAY -> BondMoment.PLAY
            CareSceneAction.PET -> BondMoment.PET
            else -> ritual()
        })
    }

    /** A vivid game can lead to play. A fading memory only prompts a quieter look or visit. */
    private fun emotionalOuting(effect: EmotionalEffect): Outing {
        val vivid: Boolean = effect.strength >= .4f
        val preferred = when (effect.emotion) {
            CompanionEmotion.EXCITED -> when {
                !vivid -> Outing.RETURN
                pet == PetType.CORGI -> Outing.TOGETHER
                pet == PetType.GINGER -> Outing.GAME
                else -> Outing.LIGHTS
            }
            CompanionEmotion.CURIOUS -> if (vivid) Outing.DISCOVER else Outing.RETURN
            CompanionEmotion.CLOSE -> when {
                !vivid -> Outing.VISIT
                pet == PetType.GINGER -> Outing.COMPANY
                pet == PetType.LUMI -> Outing.RETURN
                else -> Outing.VISIT
            }
            CompanionEmotion.SERENE -> Outing.QUIET
        }
        if (preferred != previous && preferred != penultimate) return preferred
        return listOf(Outing.VISIT, Outing.COMPANY, Outing.QUIET).first { it != previous && it != penultimate }
    }

    private fun choose(time: Int, ritual: BondMoment?): Outing {
        val evening = time >= 20 || time < 6
        val options = mutableListOf(Outing.DISCOVER, Outing.VISIT, Outing.QUIET, Outing.GAME)
        if (hasSurroundings) repeat(3) { options.add(Outing.DISCOVER) }
        // A dog follows a scent back, a cat watches nearby, a fox leads the way.
        val signature: Outing = when (pet) {
            PetType.CORGI -> Outing.RETURN
            PetType.GINGER -> Outing.COMPANY
            else -> Outing.FOLLOW
        }
        repeat(if (stage == PetStage.BABY) 2 else 3) { options.add(signature) }
        when {
            evening && pet == PetType.LUMI -> repeat(4) { options.add(Outing.LIGHTS) }
            evening -> repeat(3) { options.add(Outing.QUIET) }
            time < 12 -> repeat(2) { options.add(Outing.DISCOVER) }
            time < 17 -> repeat(2) { options.add(Outing.GAME) }
            else -> repeat(2) { options.add(Outing.VISIT) }
        }
        val preference = when (ritual ?: personality.temperament.gesture) {
            BondMoment.PLAY -> Outing.GAME
            BondMoment.PET -> Outing.VISIT
            BondMoment.FEED -> Outing.QUIET
            else -> null
        }
        if (preference != null) repeat(if (ritual != null) 4 else 2) { options.add(preference) }
        if (stage == PetStage.BABY) options.add(Outing.QUIET)
        profile?.let { growth ->
            if (growth.stage == PetStage.BABY) {
                repeat(1 + ((.5f - growth.independence) * 6).toInt()) { options.add(Outing.VISIT) }
                options.add(Outing.TOGETHER)
            } else {
                repeat((growth.independence * 3).toInt()) { options.add(Outing.DISCOVER) }
                options.add(Outing.RETURN)
                if (ritual == null) when (growth.childhoodMoment) {
                    BondMoment.PLAY -> options.add(Outing.GAME)
                    BondMoment.PET -> options.add(Outing.RETURN)
                    BondMoment.FEED -> options.add(Outing.QUIET)
                    else -> Unit
                }
            }
        }
        // Keep the remaining weights. Even different games can repeat the same play animation.
        val justPlayed: Boolean = previous?.steps?.contains(RoutineStep.PLAY) == true
        options.removeAll { it == previous || it == penultimate || (justPlayed && RoutineStep.PLAY in it.steps) }
        return options[random.nextInt(0, options.size)]
    }

    private companion object {
        val QUIET_ACTIONS: Set<CareSceneAction> = setOf(CareSceneAction.REST, CareSceneAction.FEED)
    }
}
