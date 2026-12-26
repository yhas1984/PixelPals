package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** Offsets measured from the eyes, positive towards the box and down the screen. */
internal data class ImpReach(val gripX: Float, val gripY: Float, val strikeX: Float, val strikeY: Float, val pirate: Boolean)

/** A wind-up toy. The lid, spring, free star and actor all share the same clock. */
internal class ImpBoxPlay(stage: PetStage, private val visit: SignatureVisit, measured: ImpReach?) {
    val spot = visit.spot
    val baby = visit.baby
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
    private val hand = measured ?: ImpReach(16f, size * .23f, if (baby) 30f else 68f, 19f, false)
    val pirate = hand.pirate
    private val side = spot.direction
    private val strength = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    val active get() = visit.phase == SignatureVisit.Phase.ACTION
    val playing get() = active || visit.phase == SignatureVisit.Phase.BOARD || visit.phase == SignatureVisit.Phase.DISMOUNT
    val contact get() = visit.contact
    // At the last-resort corner the entire wall is occupied. Bring the box
    // past the front row so that the spring and its touch target stay clear.
    private val drift = when {
        spot.width < 120f -> 250f
        spot.width < 160f -> 155f
        else -> 0f
    }
    private val base = spot.floor.coerceAtMost(628f)
    val boxX get() = spot.x + side * drift * contact
    val floor get() = mix(spot.floor, base, contact)
    val width get() = mix(spot.width, 226f, contact)
    val standDistance = drift + if (baby) 179f else 224f
    private val waitingX = spot.x + side * standDistance
    private val waitingY = base - size * .61f - 12f
    val eyeHeight = size * .61f
    var x = waitingX
        private set
    var y = waitingY
        private set
    val offsetX get() = (x - waitingX) * contact
    val lift get() = (spot.floor.coerceAtMost(680f) - eyeHeight - y) * contact
    var frame = 0
        private set
    var tilt = 0f
        private set
    var arm = 0f
        private set
    var turns = 0f
        private set
    var lid = 0f
        private set
    var press = 0f
        private set
    var spring = 0f
        private set
    var starX = spot.x
        private set
    var starY = spot.floor
        private set
    var spin = 0f
        private set

    private var start = TIMEOUT
    var answered = false
        private set
    // Remap the remaining part of the visit to the chosen ending, including an early tap.
    private val closingClock get() = (if (answered) RETURN else 1.64f) / (1f - start / LENGTH)
    val seconds: Float get() {
        val progress = visit.pose.progress
        return if (progress * LENGTH < start) progress * LENGTH else start + (progress - start / LENGTH) * closingClock
    }
    val reply get() = seconds - start
    val offering get() = active && !answered && seconds >= 3.92f && reply < 0f
    val invitation get() = ease(seconds - 3.77f, .34f) * (1f - ease(reply, .18f))
    val flying get() = answered && reply in LAUNCH..LAND
    val scale get() = width / 192f
    val crankX get() = 147f + 10f * cos(turns * TAU)
    val crankY get() = 132f + 15f * sin(turns * TAU)
    val knobX get() = boxX + side * (crankX - 96f) * scale
    val knobY get() = floor + (crankY - 192f) * scale
    val buttonX get() = boxX + side * 16f * scale
    val buttonY get() = floor + (-114f + 5f * press) * scale
    private val springX get() = boxX - side * 20f * scale
    private val springY get() = floor - (67f + 89f * spring) * scale
    val striking get() = answered && abs(reply - STRIKE) < .07f
    val impactX = if (baby) 147f else 128f
    val impactHeight = if (baby) 212f else 232f

    fun overToy(px: Float, py: Float) = hypot(px - starX, py - starY) <= 68f ||
        (abs(px - boxX) <= width * .46f && py in (floor - width * .69f)..floor)
    fun contains(px: Float, py: Float) = offering && hypot(px - starX, py - starY) <= 68f

    fun bounce(): Boolean {
        if (!offering) return false
        start = seconds
        answered = true
        return true
    }

    fun advance(delta: Float) {
        val clock = if (answered || seconds >= TIMEOUT) closingClock else LENGTH
        visit.pose.advance(delta, clock * if (baby) 1.08f else 1f)
        val t = seconds
        val r = reply
        turns = if (baby) .62f * ease(t - .58f, .52f) - .17f * ease(t - 1.1f, .20f) +
            .55f * ease(t - 1.3f, .45f) else 2f * ease(t - .57f, 1.18f)
        press = ease(t - 2.24f, .17f) * (1f - ease(t - 2.49f, .14f))
        val close = if (answered) r - 2.63f else r - .65f
        lid = ease(t - 2.63f, .33f) * (1f - ease(close, .45f))
        val pop = t - 2.85f
        spring = ease(pop, .32f) + .36f * ring(pop - .32f)
        if (!answered) spring *= 1f - ease(r, .65f)
        else spring = when {
            r < LAUNCH -> spring - .55f * ease(r, LAUNCH)
            r < LAND -> .45f + .55f * ease(r - LAUNCH, .25f) + .18f * ring(r - LAUNCH - .25f)
            else -> (1f - .29f * ring(r - LAND)) * (1f - ease(r - 2.17f, .50f))
        }
        starX = springX
        starY = springY
        spin = 12f * ring(pop - .32f) * (1f - ease(r, .22f))
        tilt = 0f
        arm = 0f
        x = waitingX
        y = waitingY
        if (answered) returnStar(r) else windAndWatch(t, r)
    }

    private fun windAndWatch(t: Float, r: Float) {
        val grip = ease(t - .08f, .46f) * (1f - ease(t - 2.49f, .42f))
        val up = ease(t - 1.78f, .46f)
        val reach = arc(up)
        val recoil = arc(ease(t - 2.79f, if (baby) .72f else .82f))
        val flutter = if (baby) arc(ease(t - 3.51f, .42f)) else 0f
        val waiting = ease(t - 3.65f, .46f) * (1f - ease(r, .58f))
        val effort = sin(turns * TAU)
        arm = grip * (mix(12f * effort, 6f * press, up) - 5f * reach)
        x = mix(waitingX, mix(knobX, buttonX, up) + side * hand.gripX, grip) +
            side * (recoil * 37f - waiting * 16f) * strength
        y = mix(waitingY, mix(knobY - 5f, buttonY, up) - hand.gripY - arm - 34f * reach, grip) -
            (recoil * (if (baby) 83f else 52f) + 22f * flutter + 6f * waiting * sin(t * 4f)) * strength
        tilt = -13f * recoil + 6f * flutter + 4f * waiting
        frame = when {
            t < .18f -> 0
            t < .39f -> 9
            t < 1.87f -> 2
            t < 2.15f -> 3
            t < 2.64f -> 2
            t < 2.86f -> 4
            t < 3.39f -> 6
            t < 3.70f -> 1
            t < 4.08f -> 7
            r < .48f -> 9
            r < 1.03f -> 7
            r < 1.36f -> 1
            else -> 0
        }
    }

    private fun returnStar(r: Float) {
        val targetX = boxX + side * impactX
        val impactY = base - impactHeight
        if (flying) {
            val out = r <= STRIKE
            // Brief anticipation at contact keeps the bat readable at low frame rates.
            val fraction = if (out) (r - LAUNCH) / (STRIKE - LAUNCH) else (LAND - r) / (LAND - STRIKE)
            val distance = fraction + fraction * fraction * (1f - fraction)
            val origin = floor - (67f + 89f * if (out) .45f else 1f) * scale
            starX = mix(springX, targetX, distance)
            starY = mix(origin, impactY, distance) - arc(distance) * (if (out) 102f else 87f) * strength
            // Present a point horizontally to the fist, away from the baby's nose.
            spin = distance * if (baby) 162f else 288f
        }
        val lunge = ease(r - .38f, .59f) * (1f - ease(r - 1.23f, .65f))
        val rebound = arc(ease(r - 1.25f, .81f))
        val cheer = arc(ease(r - 2.11f, .96f))
        val waiting = 1f - ease(r, .42f)
        x = mix(waitingX, targetX + side * (hand.strikeX + 30f), lunge) +
            side * (27f * rebound - 16f * waiting * strength)
        y = mix(waitingY, impactY - hand.strikeY, lunge) -
            (29f * rebound + (if (baby) 44f else 26f) * cheer + 6f * waiting * sin(seconds * 4f)) * strength
        tilt = 4f * waiting - 9f * rebound + 7f * cheer
        frame = when {
            r < .23f -> 9
            r < .58f -> 7
            r < .93f -> if (baby) 4 else 7
            r < 1.29f -> if (baby) 5 else 8
            r < 1.67f -> 6
            r < 2.08f -> 1
            r < 2.42f -> 9
            r < 2.79f -> 1
            else -> 0
        }
    }

    private fun ring(age: Float) = if (age <= 0f || age > 1.12f) 0f else sin(age * 16f) * exp(-4.4f * age)
    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun arc(t: Float) = 4f * t * (1f - t)

    companion object {
        const val LAUNCH = .26f
        const val STRIKE = 1.09f
        const val LAND = 1.98f
        private const val TIMEOUT = 6.50f
        private const val RETURN = 3.44f
        private const val LENGTH = TIMEOUT + RETURN
        private const val TAU = 2f * PI.toFloat()
    }
}
