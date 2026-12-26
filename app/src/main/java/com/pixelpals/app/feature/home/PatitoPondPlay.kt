package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot
import kotlin.math.sin

/** The feet follow a flight arc on land. In the pool the painted wake follows the waterline. */
internal class PatitoPondPlay(stage: PetStage, private val visit: SignatureVisit) {
    val baby = stage == PetStage.BABY
    val spot = visit.spot
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.PATITO, stage)
    private val direction = spot.direction
    private val width = widthFor(spot)
    // Leave room for the original atlas's widest wake at the outermost slot.
    private val reach = minOf(width * if (baby) .135f else .092f,
        (minOf(spot.x, 1000f - spot.x) - 87f).coerceAtLeast(0f))
    val standDistance = width * .46f + size * .39f + 12f
    val surface = spot.floor - .445f * spot.width
    val outgoingLeft = direction < 0f
    val strength = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    val swimming: Boolean get() = visit.phase == SignatureVisit.Phase.ACTION
    val entering: Boolean get() = visit.phase == SignatureVisit.Phase.BOARD
    val leaving: Boolean get() = visit.phase == SignatureVisit.Phase.DISMOUNT
    val exitTime: Float get() = visit.crossing
    val playing: Boolean get() = swimming || entering || leaving
    val seconds: Float get() = visit.pose.progress * LENGTH
    val mirrored: Boolean get() = if (entering || swimming && seconds < 2.16f) !outgoingLeft else outgoingLeft

    private var touched = Float.NaN
    var popX = 0f
        private set
    var popY = 0f
        private set
    val answered: Boolean get() = !touched.isNaN()
    val reply: Float get() = seconds - if (answered) touched else TIMEOUT
    val offering: Boolean get() = swimming && !answered && seconds >= 3.18f && reply < 0f
    val bubbleX: Float get() = spot.x + direction * (width * (.22f + .37f * rise) + 5f * sin(seconds * 4f))
    val bubbleY: Float get() = surface - 9f - 76f * rise + 6f * sin(seconds * 5f) -
        if (answered) 0f else 68f * ease(reply, .80f)
    val bubbleScale: Float get() = if (!swimming || answered) 0f else
        rise * (1f - ease(reply, .80f)) * (1f + .06f * sin(seconds * 7f))
    private val rise: Float get() = ease(seconds - 2.60f, .66f)
    fun contains(x: Float, y: Float) = offering && hypot(x - bubbleX, y - bubbleY) <= 64f

    fun pop(): Boolean {
        if (!offering) return false
        popX = bubbleX
        popY = bubbleY
        touched = seconds
        return true
    }

    fun advance(delta: Float) {
        visit.pose.advance(delta, LENGTH * if (baby) 1.10f else 1f)
        // No idle wait at the edge for an early answer.
        if (answered && reply >= RECOVERY) visit.pose.cancel()
    }

    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
    private fun arc(t: Float) = 4f * t * (1f - t)

    // The beak goes under first. Turn only while the whole duck is below the water.
    val depth: Float get() = if (!swimming) 0f else
        ease(seconds - 1.64f, .46f) * (1f - ease(seconds - 2.23f, .48f))
    private val stroke: Float get() = seconds * (if (baby) 1.65f else 1.30f)
    private val traverse: Float get() = 1f - 2f * ease(seconds - .15f, 1.75f) +
        .73f * ease(seconds - 2.20f, 1.08f) + 1.27f * ease(reply, 2.06f)
    private val flight: Float get() = ((visit.crossing - .11f) / .77f).coerceIn(0f, 1f)
    private val waterWeight: Float get() = when {
        entering -> ease(flight, 1f)
        leaving -> 1f - ease(flight, 1f)
        swimming -> 1f
        else -> 0f
    }

    val offsetX: Float get() = direction * (reach * (if (swimming) traverse else 1f) - standDistance) * waterWeight
    val x: Float get() = spot.x + direction * standDistance + offsetX
    val floorOffset: Float get() = (spot.floor - 680f).coerceAtLeast(0f) * waterWeight

    // Two quick splashes from a hatchling, one sustained wing beat from the adult.
    val jump: Float get() {
        if (!answered || !swimming) return 0f
        val start = if (baby && reply >= .96f) 1.04f else .17f
        return ((reply - start) / if (baby) .66f else 1.24f).coerceIn(0f, 1f)
    }
    val airborne: Boolean get() = jump > 0f && jump < 1f
    val overWater: Boolean get() = swimming || entering && flight > .55f || leaving && flight < .45f

    // The flight bank is anchored on the feet. Submerge the legs and belly as the
    // support changes from the painted wake to the feet, keeping the head continuous.
    private fun submerged(t: Float, launch: Float, landing: Float): Float {
        val distance = 1f - 2f * t
        return distance * distance * if (distance > 0f) launch else landing
    }

    private val launchDepth = when {
        baby -> if (visit.sailor) 50f else 56f
        else -> if (visit.sailor) 80f else 103f
    }
    private val landingDepth = if (baby) 28f else 47f

    val lift: Float get() {
        if (!playing) return 0f
        val rim = (spot.floor - surface - size * .04f) * waterWeight
        if (!swimming) {
            if (flight <= 0f || flight >= 1f) return rim
            val depth = if (entering) submerged(flight, 0f, landingDepth)
                else submerged(flight, if (baby) 39f else 69f, 0f)
            return rim + arc(flight) * (if (baby) 92f else 112f) - depth
        }
        val bounce = arc(jump) * (if (baby) 52f else 112f) * strength.coerceIn(.84f, 1.13f)
        val bob = 3.6f * sin(stroke * 6.283185f) * (1f - depth)
        val draft = if (airborne) submerged(jump, launchDepth, landingDepth) else 0f
        return rim + bob + bounce - depth * size * .84f - draft
    }

    private fun wing(t: Float): Int = when {
        t < .17f -> 4
        t < .34f -> 9
        t < .51f -> 5
        t < .68f -> 9
        t < .85f -> 6
        else -> 7
    }

    val frame: Int get() = when {
        !playing -> 8
        !swimming -> when {
            flight <= 0f -> if (entering) 8 else 2
            flight >= 1f -> if (entering) 2 else 8
            else -> wing(flight)
        }
        airborne -> wing(jump)
        seconds < .32f -> 2
        seconds in 1.57f..2.64f -> 3
        seconds < 2.97f && seconds > 2.64f -> 2
        offering -> if (seconds in 3.97f..4.22f) 1 else 0
        reply > 2.08f -> 2
        !answered && reply in .48f..1.02f -> 3
        answered && (reply < .17f || baby && reply in .85f..1.04f) -> 3
        else -> when ((stroke * 3f).toInt() % 3) {
            0 -> 0
            1 -> 1
            else -> 2
        }
    }

    companion object {
        private const val TIMEOUT = 5.34f
        private const val RECOVERY = 2.44f
        private const val LENGTH = TIMEOUT + RECOVERY

        // Shelf slots are shallower. Keep room for the adult's wings and the near rim.
        fun widthFor(spot: SignatureSpot) = maxOf(198f, spot.width)
    }
}
