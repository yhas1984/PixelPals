package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.hypot
import kotlin.math.sin

/** A pad or tongue tip in room units, measured from the actor centre and the floor under its feet. */
internal data class MokiLandmark(val side: Float, val height: Float)
internal class MokiReach(
    val pads: List<MokiLandmark>,
    val tongue: MokiLandmark,
    val curl: MokiLandmark,
    val aimCorrection: Float = 0f,
)

/** The clock belongs to the visit. Interrupting the visit also releases the insect and the perch. */
internal class MokiTerrariumPlay(
    stage: PetStage,
    val spot: SignatureSpot,
    private val pose: HabitatEncounter,
    reach: MokiReach?,
    private val amplitude: Float,
) {
    val baby = stage == PetStage.BABY
    val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(PetType.MOKI, stage)
    private val dir = spot.direction
    private val w = spot.width
    val standDistance = .38f * w + .49f * size + 12f
    private val ground = spot.floor - .04f * size
    private val rise = maxOf(.81f * w, .58f * size)
    private val perch = maxOf(.085f * size, .45f * size + 14f - minOf(spot.x, 1000f - spot.x))
    val perchX = spot.x + dir * perch
    val perchY: Float get() = ground - rise + flex
    private val tip = reach?.tongue ?: MokiLandmark(size * .39f, size * .15f)
    private val curl = reach?.curl ?: tip
    private val lunge = .16f * size
    // The tongue takes up nearly half of the strike cell. Keep the nose planted through that crop change.
    private val aim = (lunge - (reach?.aimCorrection ?: 0f))
        .coerceAtLeast(.41f * size + 8f - minOf(perchX, 1000f - perchX))
    private val pad = reach?.pads ?: listOf(
        MokiLandmark(size * .34f, size * .10f), MokiLandmark(size * .32f, size * .29f),
        MokiLandmark(size * .22f, size * .44f), MokiLandmark(size * .14f, size * .49f))
    // Each front foot plants on the side of the glass, then the back feet follow over the lid.
    private val holdSide = floatArrayOf(.36f * w, .35f * w, .31f * w, .20f * w)
    private val holdHeight = floatArrayOf(.21f * rise, .56f * rise, .81f * rise, .98f * rise)
    private val side = FloatArray(4) { holdSide[it] + pad[it].side }
    private val height = FloatArray(4) { (holdHeight[it] - pad[it].height).coerceAtLeast(0f) }
    val seconds: Float get() = pose.progress * DURATION
    private val t: Float get() = seconds
    private var tapped = -1f
    private var fromX = 0f
    private var fromY = 0f
    val answered: Boolean get() = tapped >= 0f
    private val sinceTap: Float get() = if (answered) t - tapped else -1f
    val offering: Boolean get() = pose.active && !answered && t in OFFER..<ESCAPE
    val striking: Boolean get() = sinceTap in STRIKE..<RETRACT
    val gripping: Boolean get() = t in .79f..<1.87f
    val perched: Boolean get() = t in 2.45f..<7.12f
    val mirrored: Boolean get() = (dir > 0) xor (t in 2.53f..<8.16f)

    private fun ease(start: Float, end: Float) = GroundGait.progress(t - start, end - start)
    private fun between(a: Float, b: Float, start: Float, end: Float) = a + (b - a) * ease(start, end)
    private fun arc(start: Float, end: Float): Float {
        val p = ((t - start) / (end - start)).coerceIn(0f, 1f)
        return 4f * p * (1f - p)
    }

    val frame: Int get() = when {
        t < .18f -> 3
        t < .32f -> 19
        t < .79f -> 4 + ((t - .32f) / .12f).toInt()
        t < 1.04f -> 8
        t < 1.33f -> 9
        t < 1.61f -> 10
        t < 1.87f -> 11
        t < 2.02f -> 10
        t < 2.17f -> 9
        t < 2.32f -> 8
        t < 2.45f -> 4
        t < 2.53f -> 19
        t < 3.02f -> 0
        t < OFFER -> 2
        sinceTap in .15f..<STRIKE -> 13
        sinceTap in STRIKE..<CURL -> 14
        sinceTap in CURL..<RETRACT -> 15
        sinceTap in RETRACT..<1.19f -> 16
        sinceTap in 1.19f..<1.52f -> 1
        t < ESCAPE && !answered -> if (t in 3.86f..<4.12f || t in 4.85f..<5.05f) 1 else 3
        t < 6.32f -> if (!answered || t < tapped + 1.66f) 3 else 0
        t < 6.78f -> 1
        t < 6.97f -> 3
        t < 7.12f -> 19
        t < 7.26f -> 4
        t < 7.40f -> 8
        t < 7.89f -> 18
        t < 8.16f -> 19
        t < 8.36f -> 1
        else -> 0
    }

    val grip: Int get() = if (gripping) frame - 8 else -1
    val gripX: Float get() = spot.x + dir * holdSide[grip]
    val gripY: Float get() = ground - height[grip] - pad[grip].height
    val branch: Float get() = ease(.18f, 1.30f) - ease(7.46f, 8.29f)
    private val flex: Float get() = (if (baby) 4f else 7f) *
        (arc(2.36f, 2.69f) + arc(6.96f, 7.31f) + if (answered) arc(tapped + .30f, tapped + .73f) else 0f)
    val depth: Float get() = (spot.floor - 680f).coerceAtLeast(0f) * (ease(.10f, .78f) - ease(7.95f, 8.48f))
    val roll: Float get() = between(-16f, 29f, 7.40f, 7.89f)
    val camouflage: Float get() = ease(2.55f, 2.78f) - ease(2.83f, 3.02f)
    private fun climb(start: Float, grips: FloatArray, end: Float): Float = when {
        t < .93f -> between(start, grips[0], .22f, .84f)
        t < 1.22f -> between(grips[0], grips[1], .93f, 1.10f)
        t < 1.50f -> between(grips[1], grips[2], 1.22f, 1.40f)
        t < 1.77f -> between(grips[2], grips[3], 1.50f, 1.68f)
        else -> between(grips[3], end, 1.77f, 2.45f)
    }

    val offsetX: Float get() {
        val distance = when {
            t < 2.45f -> climb(standDistance, side, perch)
            sinceTap in 0f..<.15f -> perch
            sinceTap in .15f..<STRIKE -> perch + aim + size * .028f * ease(tapped + .21f, tapped + STRIKE)
            sinceTap in STRIKE..<1.17f -> perch + lunge * (1f - ease(tapped + RETRACT, tapped + 1.14f))
            else -> perch + (standDistance - perch) * (.25f * ease(6.99f, 7.43f) + .75f * ease(7.30f, 7.96f))
        }
        return dir * (distance - standDistance)
    }

    val lift: Float get() {
        if (t < 2.45f) return climb(0f, height, rise) - flex
        if (t < 7.31f) return rise - flex
        val p = ((t - 7.31f) / .58f).coerceIn(0f, 1f)
        return rise * (1f - p * p) + size * .10f * amplitude * arc(7.31f, 7.89f)
    }

    val bugAlpha: Float get() = when {
        answered -> 1f - ease(tapped + CURL, tapped + RETRACT)
        else -> ease(2.02f, 2.58f) - ease(5.96f, 6.38f)
    }
    private val flutter: Float get() = (if (baby) 20f else 29f) * amplitude
    private val contact: MokiLandmark get() = if (sinceTap >= CURL) curl else tip
    val insectX: Float get() {
        if (answered) return between(fromX, perchX + dir * (lunge + contact.side), tapped, tapped + STRIKE)
        val away = 125f * ease(ESCAPE, 6.45f)
        return perchX + dir * between(.40f * size, .70f * size + flutter * sin(t * 3.5f) + away, 2.02f, OFFER)
    }
    val insectY: Float get() {
        if (answered) return between(fromY, perchY - contact.height, tapped, tapped + STRIKE) -
            12f * arc(tapped, tapped + STRIKE)
        return between(ground - rise * .57f, perchY - .51f * size + flutter * sin(t * 5f), 2.02f, OFFER) -
            49f * arc(2.02f, OFFER) - 109f * ease(ESCAPE, 6.45f)
    }

    fun contains(x: Float, y: Float) = offering && hypot(x - insectX, y - insectY) <= 68f
    fun catchInsect(): Boolean {
        if (!offering) return false
        fromX = insectX
        fromY = insectY
        tapped = t
        return true
    }

    companion object {
        const val DURATION = 8.55f
        const val OFFER = 3.08f
        const val ESCAPE = 5.42f
        const val STRIKE = .52f
        const val CURL = .68f
        const val RETRACT = .85f
    }
}
