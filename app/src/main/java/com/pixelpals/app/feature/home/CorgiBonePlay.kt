package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiArtworkScale
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.CorgiTurnMotion
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/** Search, pick up, turn inward, approach the player, offer, and put the same toy back. */
internal class CorgiBonePlay(
    private val stage: PetStage,
    private val spot: SignatureSpot,
    private val pose: HabitatEncounter,
    amplitude: Float,
    private val uniform: FirefighterArt? = null,
) {
    private val baby = stage == PetStage.BABY
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.CORGI, stage)
    private val pixel = size * CorgiArtworkScale.ORIGINAL_CELL / 256f
    internal val firefighter: Boolean get() = uniform != null
    private val bow = if (firefighter) 2 else CorgiExpression.bowFrame(stage)
    private val reach = if (firefighter) (if (baby) 50f else 60f) else if (baby) 34f else 59f
    val standDistance = maxOf(reach * pixel, 140f - minOf(spot.x, 1000f - spot.x))
    private val standX = spot.x + spot.direction * standDistance
    val floor = (slotY(spot) + .04f * size + (256f * CorgiArtworkScale.ORIGINAL_GROUND -
        (uniform?.jaw(NOSE, false)?.y ?: if (baby) 244f else 229f)) * pixel).coerceIn(430f, 748f)
    private val walk = minOf(abs(500f - standX), size * .82f * amplitude, spot.width * 1.18f)
    private val depth = minOf(walk * .31f, (690f - floor).coerceAtLeast(0f))
    private val path = hypot(walk, depth)
    private val t: Float get() = pose.progress * DURATION
    private var answeredAt = -1f
    val answered: Boolean get() = answeredAt >= 0f
    val held: Boolean get() = t in BITE..<DROP
    val offering: Boolean get() = t in OFFER..<LEAVE
    val facingLeft: Boolean get() = (spot.direction > 0f) xor (t in (TURN + .32f)..<LEAVE)
    val toyWidth: Float = width(spot, stage)
    private fun ease(start: Float, end: Float): Float = GroundGait.progress(t - start, end - start)
    private val travel: Float get() = ease(WALK, PRESENT) - ease(BACK, LOWER)
    val dogOffset: Float get() = spot.direction * walk * travel
    val depthOffset: Float get() = depth * travel
    val frame: Int get() = when {
        t < .24f -> bow
        t < 1.42f -> NOSE
        t < TURN -> bow
        t < WALK -> CorgiTurnMotion.poseAt(t - TURN).frame
        t < PRESENT -> CorgiGait.frameAt(path * travel, size)
        t < OFFER -> CorgiTurnMotion.poseAt(t - PRESENT).frame
        t < LEAVE -> 22
        t < BACK -> CorgiTurnMotion.poseAt(.32f + t - LEAVE).frame
        t < LOWER -> CorgiGait.frameAt(path * (1f - travel), size)
        t < 6.54f -> bow
        t < 7.18f -> NOSE
        t < 7.39f -> bow
        else -> 0
    }

    private fun pulse(start: Float, length: Float): Float =
        sin(PI.toFloat() * ((t - start) / length).coerceIn(0f, 1f)).coerceAtLeast(0f)

    val headLift: Float get() = when {
        t < TURN -> 1f - ease(.24f, .57f) + .42f * pulse(.59f, .38f) +
            .13f * pulse(BITE, .17f) + ease(1.23f, 1.42f)
        else -> 1f - ease(6.54f, DROP) + ease(6.92f, 7.18f)
    }

    val gesture: String get() = if (offering) "offer" else "bow"
    val gestureSeconds: Float get() = when {
        offering -> t - OFFER
        t < .24f -> t
        t in 1.42f..<TURN -> .25f + (t - 1.42f) * 2f
        t in LOWER..<6.54f -> t - LOWER
        t in 7.18f..<7.39f -> .25f + t - 7.18f
        else -> 0f
    }

    val tug: Float get() = if (answered) pulse(answeredAt, minOf(.46f, LEAVE - answeredAt)) else 0f
    val bite: Float get() = pulse(BITE, .24f) + .65f * pulse(1.29f, .18f) + .6f * tug
    val tilt: Float get() = when {
        !held -> -12f * spot.direction
        t < TURN -> -12f * spot.direction * (1f - ease(BITE, TURN))
        t > LOWER -> -12f * spot.direction * ease(LOWER, DROP)
        offering -> 8f * sin((t - OFFER) * 6f) * pulse(OFFER, LEAVE - OFFER) + 10f * tug
        else -> 3f * sin(t * 11f)
    }

    // Last rendered jaw position in room coordinates, including articulation and mirroring.
    var mouthX: Float = spot.x
        private set
    var mouthY: Float = slotY(spot)
        private set

    fun locateMouth(x: Float, y: Float) {
        mouthX = x
        mouthY = y
    }

    // Measured inside the mouth, before camera scaling. Explorer shares the jaw landmarks.
    fun jaw(frame: Int): Jaw = uniform?.jaw(frame, facingLeft) ?: (if (baby) puppyJaw else adultJaw).getValue(frame)
    class Jaw(val x: Float, val y: Float)

    fun answer(x: Float, y: Float): Boolean {
        if (!offering || abs(x - mouthX) > toyWidth * .6f || abs(y - mouthY) > toyWidth * .34f) return false
        if (!answered) answeredAt = t
        return true
    }

    companion object {
        const val NOSE = 3
        const val DURATION = 7.5f
        const val BITE = 1.04f
        private const val TURN = 1.54f
        private const val WALK = TURN + CorgiTurnMotion.DURATION_SECONDS
        private const val PRESENT = 3.24f
        const val OFFER = PRESENT + .24f
        private const val LEAVE = 5f
        private const val BACK = LEAVE + .24f
        private const val LOWER = 6.38f
        const val DROP = 6.84f
        private val adultJaw = mapOf(
            0 to Jaw(186f, 160f), NOSE to Jaw(187f, 229f),
            10 to Jaw(218f, 145f), 11 to Jaw(210f, 137f), 12 to Jaw(218f, 147f), 13 to Jaw(209f, 139f),
            20 to Jaw(169f, 164f), 21 to Jaw(161f, 160f), 22 to Jaw(130f, 159f))
        private val puppyJaw = mapOf(
            0 to Jaw(176f, 170f), 2 to Jaw(182f, 199f), NOSE to Jaw(162f, 244f),
            10 to Jaw(181f, 160f), 11 to Jaw(185f, 156f), 12 to Jaw(180f, 163f), 13 to Jaw(182f, 156f),
            20 to Jaw(157f, 174f), 21 to Jaw(148f, 172f), 22 to Jaw(134f, 172f))
        fun slotY(spot: SignatureSpot): Float = spot.floor - .19f * spot.width - 6f
        fun width(spot: SignatureSpot, stage: PetStage): Float = minOf(spot.width * .79f,
            if (stage == PetStage.BABY) 88f else 122f)
    }
}
