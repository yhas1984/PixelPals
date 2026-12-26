package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** One left-to-right run, mirrored as a unit for the opposite corner.
 * The runners follow the packed snow. Yuki's contact point rotates with the blanket. */
internal class YukiSledPlay(stage: PetStage, private val visit: SignatureVisit, val aviator: Boolean) {
    val spot = visit.spot
    val baby = visit.baby
    private val side = spot.direction
    private val park = local(spot.x)
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
    private val padding = size * .04f
    private val power = ((visit.rhythm?.amplitude ?: 1f) * visit.accent).coerceIn(.75f, 1.15f)
    val standDistance = 331f - park
    private val standY = spot.floor.coerceAtMost(680f)
    private val rideWidth = if (baby) 213f else 244f
    private val stop = if (baby) 682f else 715f
    private val finish = stop + if (baby) 159f else 177f
    val endX get() = local(finish)
    val playing get() = active || visit.phase == SignatureVisit.Phase.BOARD || visit.phase == SignatureVisit.Phase.DISMOUNT
    val active get() = visit.phase == SignatureVisit.Phase.ACTION
    val seconds get() = visit.pose.progress * DURATION
    val offering get() = active && !boosted && seconds in .14f..1.94f
    val flakeX = local(FLAKE_X)
    val flakeY = 322f
    var boosted = false
        private set
    private var boostAt = -1f
    val flash get() = if (boosted) (seconds - boostAt) / .64f else -1f
    fun contains(x: Float, y: Float) = offering && nearFlake(x, y)
    private fun nearFlake(x: Float, y: Float) = hypot(x - flakeX, y - flakeY) <= 73f
    fun busyAt(x: Float, y: Float) = playing && ((!offering && nearFlake(x, y)) ||
        (abs(local(x) - railX) < width * .53f && y in railY - width * .66f..railY + 25f))
    fun boost(): Boolean {
        if (!offering) return false
        boostAt = seconds
        boosted = true
        return true
    }

    private fun local(x: Float) = if (side > 0) x else 1000f - x
    private fun ease(age: Float, length: Float) = GroundGait.progress(age, length)
    private fun unit(age: Float, length: Float) = (age / length).coerceIn(0f, 1f)
    private fun mix(from: Float, to: Float, t: Float) = from + (to - from) * t
    private fun arc(t: Float) = 4f * t * (1f - t)

    val hill get() = visit.contact * (1f - ease(seconds - LAND, 1.25f))
    val snow get() = visit.contact * (1f - ease(seconds - 7.72f, .82f))
    // Clear the whole footprint before the opaque part of the track crosses a prop.
    // Use the same mirrored coordinates as the painter, including the return trip.
    fun decorationScale(column: Int, row: Int): Float {
        if (!playing) return 1f
        val depth = when {
            row == HomeGrid.ROWS - 1 -> snow
            local(HomeGrid.centerX(column)) < LIP -> hill
            else -> return 1f
        }
        return 1f - ease(depth, .62f)
    }
    val landingX get() = (if (baby) 580f else 619f) + if (boosted) 25f else 0f
    val flight get() = unit(seconds - LAUNCH, LAND - LAUNCH)
    val braking get() = unit(seconds - LAND, STOP - LAND)
    val slide get() = unit(seconds - PUSH, DOCK - PUSH)
    val passenger get() = active && seconds <= HOP
    val landingAge get() = seconds - LAND
    private val airborneHeight get() = ((if (baby) 95f else 121f) * power + if (boosted) 49f else 0f)
    val width get() = mix(spot.width, rideWidth, visit.contact * (1f - ease(seconds - 7.28f, DOCK - 7.28f)))

    // Ease into the hill from rest, coast horizontally in flight, then lose speed in powder.
    val railX: Float get() {
        val t = seconds
        return when {
            !active -> mix(park, START, if (visit.phase == SignatureVisit.Phase.BOARD) visit.contact else 0f)
            t < LAUNCH -> {
                val u = unit(t - GO, LAUNCH - GO)
                val exitSpeed = (landingX - LIP) / (LAND - LAUNCH) * (LAUNCH - GO) / (LIP - START)
                mix(START, LIP, u * u * (3f - exitSpeed + (exitSpeed - 2f) * u))
            }
            t < LAND -> mix(LIP, landingX, flight)
            t < STOP -> mix(landingX, stop, braking * (2f - braking))
            t < PUSH -> stop
            else -> mix(stop, park, slide * slide * (3f - 2f * slide))
        }
    }
    val objectX get() = local(railX)
    private val dockY = spot.floor - spot.width * .20f
    private val bounce get() = if (baby) 19f * arc(unit(landingAge, .34f)) else 0f
    // At the lip the tail of the runner is still touching the slope. A point
    // mass sampled only at the pivot would drive the wood through the bank.
    private fun supportedY(x: Float, angle: Float): Float {
        val tail = rideWidth * .30f
        val rad = angle * (PI.toFloat() / 180f)
        return minOf(track(x), track(x - tail * cos(rad)) + tail * sin(rad) + 4f)
    }
    val takeoffY = supportedY(LIP, LAUNCH_PITCH)
    val railY: Float get() = when {
        !active -> mix(dockY, CREST, if (visit.phase == SignatureVisit.Phase.BOARD) visit.contact else 0f)
        seconds < LAUNCH -> supportedY(railX, pitch)
        seconds < LAND -> mix(takeoffY, FLAT, flight) - airborneHeight * arc(flight)
        else -> mix(FLAT - bounce, dockY, ease(seconds - 7.18f, DOCK - 7.18f))
    }
    val groundY get() = when {
        !active || seconds < LAUNCH -> railY
        seconds > PUSH -> mix(FLAT, dockY, ease(seconds - 7.18f, DOCK - 7.18f))
        else -> FLAT
    }
    val pitch: Float get() {
        val t = seconds
        if (!active) return 0f
        return when {
            t < LAUNCH -> {
                val x = railX.coerceAtMost(268f)
                val slope = (track(x + 40f) - track(x - 40f)) / 80f
                val u = unit(railX - 268f, LIP - 268f)
                mix(atan(slope) * 47f, LAUNCH_PITCH, u * u * (3f - 2f * u))
            }
            t < LAND -> mix(LAUNCH_PITCH, 10f, flight)
            else -> 10f * (1f - ease(landingAge, .14f)) - 9f * arc(braking) -
                (if (baby) 7f * arc(unit(landingAge, .34f)) else 0f)
        }
    }
    private val radians get() = pitch * (PI.toFloat() / 180f)
    val seatX get() = local(railX + width * SEAT * sin(radians))
    val seatY get() = railY - width * SEAT * cos(radians)
    private val hop get() = ease(seconds - HOP, .78f)
    private val shove get() = arc(ease(seconds - 6.26f, .63f))
    private val boarding get() = visit.phase == SignatureVisit.Phase.BOARD
    val actorX get() = when {
        boarding -> local(mix(331f, START, visit.contact))
        active -> mix(seatX, endX, hop) - side * 18f * shove
        visit.phase == SignatureVisit.Phase.DISMOUNT -> endX
        else -> local(331f)
    }
    val bottom get() = when {
        boarding -> mix(standY, seatY + padding, visit.contact) - 70f * arc(visit.contact)
        active -> mix(seatY + padding, END_Y, hop) - 101f * arc(hop)
        visit.phase == SignatureVisit.Phase.DISMOUNT -> END_Y
        else -> standY
    }
    val offsetX get() = if (playing) actorX - local(331f) else 0f
    val lift get() = if (playing) standY - bottom else 0f
    val lean: Float get() = when {
        boarding -> -9f * arc(visit.contact)
        !active -> 0f
        seconds < GO -> 5f * sin(seconds * 5f) * arc(unit(seconds, GO))
        seconds < LAUNCH -> pitch * .64f + 10f * arc(unit(seconds - GO, LAUNCH - GO))
        seconds < LAND -> pitch * .64f - (if (baby) 11f else 7f) * arc(flight)
        seconds < STOP -> 6.4f * (1f - ease(landingAge, .15f)) - 12f * arc(braking)
        else -> 9f * arc(hop) - 14f * shove
    }

    val frame: Int get() = when {
        boarding -> when {
            visit.contact < .06f -> 0
            visit.contact < .63f -> 6
            else -> 7
        }
        !active -> 0
        seconds < .38f -> 7
        seconds < .94f -> 9
        seconds < 1.55f -> if (baby) 2 else 1
        seconds < GO -> 7
        seconds < GO + .4f -> 4
        seconds < LAUNCH - .24f -> if (baby) 11 else 7
        seconds < LAUNCH -> 7
        flight < .27f -> 6
        flight < .72f -> if (baby) 11 else 8
        flight < 1f -> 7
        landingAge < .19f -> 3
        landingAge < .54f -> if (baby) 6 else 11
        seconds < STOP -> 7
        seconds < HOP -> 8
        hop < .67f -> 6
        hop < 1f -> 7
        seconds < 6.86f -> 5
        seconds < 7.27f -> 1
        seconds < 7.85f -> 9
        seconds < 8.19f -> 3
        else -> 0
    }

    fun advance(delta: Float) = visit.pose.advance(delta, DURATION * if (baby) 1.07f else 1f)

    companion object {
        const val GO = 2.08f
        const val LAUNCH = 3.42f
        const val LAND = 4.36f
        const val STOP = 5.19f
        const val HOP = 5.52f
        const val PUSH = 6.58f
        const val DOCK = 8.49f
        const val DURATION = 8.70f
        const val FLAKE_X = 382f
        private const val LAUNCH_PITCH = -16f
        const val START = 158f
        const val LIP = 408f
        const val FLAT = 636f
        const val CREST = 422f
        const val END_Y = 650f
        const val SEAT = 75f / 192f
        fun track(x: Float): Float {
            val u = ((x - START) / (LIP - START)).coerceIn(0f, 1f)
            val ramp = ((u - .70f) / .30f).coerceIn(0f, 1f)
            return CREST + 164f * u * u * (3f - 2f * u) - 24f * ramp * ramp
        }
    }
}
