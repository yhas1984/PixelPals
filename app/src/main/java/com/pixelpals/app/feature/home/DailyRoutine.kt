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
        DISCOVER(RoutineStep.WALK, RoutineStep.INSPECT, RoutineStep.CONNECT),
        GAME(RoutineStep.INSPECT, RoutineStep.PLAY, RoutineStep.SETTLE),
        VISIT(RoutineStep.WALK, RoutineStep.CONNECT, RoutineStep.SETTLE),
        QUIET(RoutineStep.WALK, RoutineStep.INSPECT, RoutineStep.SETTLE),
        LIGHTS(RoutineStep.WALK, RoutineStep.PLAY, RoutineStep.INSPECT)
    }

    private var previous: Outing? = null
    private var plan: Outing? = null
    private var index = 0
    private var wait = 7f + random.nextFloat() * 4f
    private var age = 0f
    private var energy = 0
    private var personality = LearnedPersonality.initial
    private var enabled = false
    internal var hasSurroundings: Boolean = false
    internal var sharedHabit: () -> SharedHabit? = { null }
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
        start(Outing.DISCOVER)
        current = null
    }

    private fun start(choice: Outing): Unit {
        previous = choice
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
    val ready: Boolean get() = enabled && (busy || wait <= 0f)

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
            if (age >= 32f || (energy < 50 && (plan == Outing.GAME || plan == Outing.LIGHTS))) interrupt()
        } else wait = (wait - dt).coerceAtLeast(0f)
    }

    fun interrupt() {
        enabled = false
        plan = null
        current = null
        inspectionTime = 0f
        wait = maxOf(wait, 6f)
    }

    /** Normalized positions allow a learned spot to survive screen size changes. */
    fun next(position: Float, favorite: Float?): RoutineStep? {
        if (!enabled) return null
        if (plan == null) {
            if (wait > 0f) return null
            val choice: Outing = chooseOuting()
            start(choice)
            val familiar = favorite?.takeIf { it in 0.08f..0.92f }
            destination = if (familiar != null && abs(position - familiar) > .12f &&
                (choice == Outing.VISIT || choice == Outing.QUIET || random.nextFloat() < .55f)) familiar
            else {
                val distance = .18f + random.nextFloat() * if (stage == PetStage.BABY) .20f else .43f
                (position + if (position < .5f) distance else -distance).coerceIn(.08f, .92f)
            }
        }
        val outing = plan ?: return null
        val step = outing.steps[index++]
        current = step
        if (index == outing.steps.size) {
            plan = null
            wait = (24f + random.nextFloat() * 22f) * personality.invitationDelay()
        }
        return step
    }

    private fun chooseOuting(): Outing {
        val action: CareSceneAction? = sharedHabit()?.action
        val first: Boolean = action != lastHabit
        lastHabit = action
        if (energy < 50 || isQuietTime) {
            return if (previous == Outing.QUIET) Outing.VISIT else Outing.QUIET
        }
        if (first && action == CareSceneAction.PLAY && previous != Outing.GAME) return Outing.GAME
        if (first && action == CareSceneAction.PET && previous != Outing.VISIT) return Outing.VISIT
        if (hasSurroundings && firstDiscovery) return Outing.DISCOVER
        return choose(hour(), when (action) {
            CareSceneAction.PLAY -> BondMoment.PLAY
            CareSceneAction.PET -> BondMoment.PET
            else -> ritual()
        })
    }

    private fun choose(time: Int, ritual: BondMoment?): Outing {
        val evening = time >= 20 || time < 6
        val options = mutableListOf(Outing.DISCOVER, Outing.VISIT, Outing.QUIET, Outing.GAME)
        if (hasSurroundings) repeat(3) { options.add(Outing.DISCOVER) }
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
        options.removeAll { it == previous }
        return options[random.nextInt(0, options.size)]
    }
}
