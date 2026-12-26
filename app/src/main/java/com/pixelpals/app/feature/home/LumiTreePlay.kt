package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot
import kotlin.math.sin

/** Distances from the centre and floor of the rendered actor to the orb in the casting pose. */
internal data class LumiReach(val side: Float, val height: Float)

/** Turn the tail to the branch, wake the canopy and offer the resulting star to the player. */
internal class LumiTreePlay(
    stage: PetStage,
    val spot: SignatureSpot,
    private val pose: HabitatEncounter,
    reach: LumiReach?,
    amplitude: Float,
) {
    val baby = stage == PetStage.BABY
    val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.LUMI, stage)
    private val orb = reach ?: LumiReach(size * .22f, size * .54f)
    private val step = minOf(size * (if (baby) .34f else .39f) * amplitude, spot.width * .76f)
    private val jump = size * (if (baby) .155f else .21f) * amplitude
    private val branch = spot.width * .36f + 12f
    val standDistance = branch + orb.side + step
    val floor = (spot.floor - spot.width * .69f - 9f + orb.height).coerceIn(430f, 740f)
    val tipX = spot.x + spot.direction * branch
    val tipY = floor - orb.height
    val crownX = spot.x + spot.direction * .082f * spot.width
    val crownY = spot.floor - .88f * spot.width
    val seconds: Float get() = pose.progress * DURATION
    private val t: Float get() = seconds
    private var caughtAt = -1f
    private var caughtX = 0f
    private var caughtY = 0f
    val answered: Boolean get() = caughtAt >= 0f
    val offering: Boolean get() = pose.active && !answered && t in OFFER..<TIMEOUT
    val touching: Boolean get() = pose.active && t in TOUCH..<RELEASE
    private val reaction: Float get() = if (answered) t - caughtAt else -1f
    private val mirrorRoom = spot.direction < 0f

    private fun ease(start: Float, end: Float): Float = GroundGait.progress(t - start, end - start)
    private fun arc(start: Float, end: Float): Float {
        val p = ((t - start) / (end - start)).coerceIn(0f, 1f)
        return 4f * p * (1f - p)
    }

    val offsetX: Float get() = -spot.direction * step * (ease(.51f, 1.08f) - ease(3.02f, 3.64f))
    val lift: Float get() {
        val bounce = if (!answered) 0f else if (baby)
            .45f * arc(caughtAt + .22f, caughtAt + .55f) + .21f * arc(caughtAt + .56f, caughtAt + .79f)
            else .59f * arc(caughtAt + .22f, caughtAt + .76f)
        return jump * (.66f * arc(.51f, 1.08f) + arc(3.02f, 3.64f) + bounce)
    }

    // Raw cells change native heading between the hop, the turn and the casting sequence.
    val mirrored: Boolean get() = mirrorRoom xor (t in .36f..<1.16f || t in 1.46f..<2.91f || t in 3.73f..<3.96f)
    val frame: Int get() = when {
        t < .21f -> 0
        t < .36f -> 2
        t < 1.16f -> hop(.51f, 1.08f)
        t < 1.26f -> 12
        t < 1.36f -> 13
        t < 1.46f -> 14
        t < 1.56f -> 13
        t < 1.77f -> 36
        t < TOUCH -> 37
        t < RELEASE -> CONTACT_FRAME
        t < 2.71f -> 37
        t < 2.91f -> 39
        t < 3.73f -> hop(3.02f, 3.64f)
        t < 3.85f -> 12
        t < 3.96f -> 13
        t < 4.07f -> 14
        reaction in 0f.. .84f -> 26
        reaction in .84f..1.07f -> 25
        answered && t < 7.12f -> 27
        t < OFFER -> 24
        t < TIMEOUT -> if (t in 5.18f..5.40f) 25 else 26
        t < 6.84f -> 24
        t < 7.12f -> 25
        t < 7.32f -> 1
        else -> 0
    }

    private fun hop(start: Float, end: Float): Int = when {
        t < start -> 16
        t >= end -> 23
        else -> 17 + ((t - start) * 6f / (end - start)).toInt().coerceIn(0, 5)
    }

    // The branch can reach higher in a crowded room. Light only travels after contact.
    val reach: Float get() = ease(1.38f, TOUCH) - ease(2.74f, 3.38f)
    val light: Float get() = ease(TOUCH, 2.43f) - ease(6.8f, 7.44f)
    val starSize: Float get() = when {
        answered -> (1f - .65f * ease(caughtAt, caughtAt + .31f)) * (1f - ease(caughtAt + .36f, caughtAt + .51f))
        else -> ease(2.75f, 3.17f) - ease(6.85f, 7.22f)
    }
    val celebration: Float get() = if (answered) ((reaction - .32f) / .86f).coerceIn(0f, 1f) else 0f

    // Updated from the same cell camera and articulated mesh as the visible fox.
    var orbX: Float = 0f
        private set
    var orbY: Float = 0f
        private set
    var pawX: Float = 0f
        private set
    var pawY: Float = 0f
        private set

    fun locateOrb(x: Float, y: Float) { orbX = x; orbY = y }
    fun locatePaw(x: Float, y: Float) { pawX = x; pawY = y }

    private val hoverX = spot.x + spot.direction * (standDistance + size * .37f)
    private val hoverY = floor - size * .75f
    private val flight: Float get() = ease(2.95f, OFFER) - ease(TIMEOUT, 7.13f)
    val starX: Float get() {
        if (answered) return caughtX + (pawX - caughtX) * ease(caughtAt, caughtAt + .36f)
        val x = hoverX + spot.direction * 10f * sin(4f * t)
        return crownX + (x - crownX) * flight
    }
    val starY: Float get() {
        if (answered) return caughtY + (pawY - caughtY) * ease(caughtAt, caughtAt + .36f) +
            7f * arc(caughtAt, caughtAt + .36f)
        val y = hoverY + 9f * sin(5f * t)
        val p = flight
        return crownY + (y - crownY) * p - 4f * p * (1f - p) * size * .54f
    }

    fun contains(x: Float, y: Float): Boolean = offering && hypot(x - starX, y - starY) <= 64f

    fun catchStar(): Boolean {
        if (!offering) return false
        caughtX = starX
        caughtY = starY
        caughtAt = t
        return true
    }

    companion object {
        const val CONTACT_FRAME = 38
        const val DURATION = 7.7f
        const val TOUCH = 1.98f
        const val RELEASE = 2.51f
        const val OFFER = 4.22f
        const val TIMEOUT = 6.39f
    }
}
