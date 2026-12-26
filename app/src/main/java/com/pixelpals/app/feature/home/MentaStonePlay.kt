package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Offsets in the equipped home camera, relative to the centre of the bottom coil. */
internal data class MentaFit(val noseX: Float, val noseHeight: Float, val tailX: Float, val tailHeight: Float,
                            val princess: Boolean)

/** Slither behind the stone, peek over its rim, coil in the light and greet a butterfly. */
internal class MentaStonePlay(stage: PetStage, private val visit: SignatureVisit, fit: MentaFit?) {
    val spot = visit.spot
    val baby = visit.baby
    private val side = spot.direction
    private val size = CompanionRestPreview.HOME_ACTOR_SIZE * PetArtworkScale.speciesSize(visit.pet, stage)
    private val marks = fit ?: MentaFit(0f, .52f * size, -.19f * size, .42f * size, false)
    val princess = marks.princess
    private val vigor = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    private val spread = if (baby) 258f else 296f
    private val drift = when {
        spot.width < 120f -> 215f
        spot.width < 160f -> 138f
        else -> 66f
    }
    val standDistance = drift + if (baby) 206f else 241f
    private val standX = spot.x + side * standDistance
    private val standY = spot.floor.coerceAtMost(680f)
    val active get() = visit.phase == SignatureVisit.Phase.ACTION
    val entering get() = visit.phase == SignatureVisit.Phase.BOARD
    val leaving get() = visit.phase == SignatureVisit.Phase.DISMOUNT
    val playing get() = active || entering || leaving
    val stoneX get() = spot.x + side * drift * visit.contact
    val floor get() = lerp(spot.floor, spot.floor.coerceIn(528f, 630f), visit.contact)
    val width get() = lerp(spot.width, spread, visit.contact)
    val rim get() = floor - width * .646f
    val perch get() = rim + width * .15f
    // Continue the approach through both sides of the stone without flashing an idle coil.
    private val sideStep get() = if (entering) 8 else 4
    val frame get() = when {
        !playing || active -> 0
        else -> sideStep + (visit.crossing * if (baby) 10f else 9f).toInt() % 4
    }
    private var start = TIMEOUT
    var answered = false
        private set
    private val duration get() = if (answered) GREETING else REST
    private val remainder get() = duration / (1f - start / LENGTH)
    val seconds: Float get() {
        val p = visit.pose.progress
        return if (p * LENGTH < start) p * LENGTH else start + (p - start / LENGTH) * remainder
    }
    val reply get() = seconds - start
    private val retreat get() = ease(reply - duration + 1.28f, 1.25f)
    val offering get() = active && !answered && seconds >= 2.76f && reply < 0f
    val onNose get() = active && answered && reply in 2.27f..3.04f
    val onTail get() = active && baby && answered && reply in 1.01f..1.34f
    val butterflyVisible get() = active && seconds > 1.9f && reply < if (answered) 4.12f else 1.53f
    val warmth get() = if (active) ease(seconds, 1.52f) * (1f - retreat) else 0f

    var coilX = 0f
        private set
    var ground = 0f
        private set
    var reveal = 0f
        private set
    var headX = 0f
        private set
    var headY = 0f
        private set
    var tilt = 0f
        private set
    var tailWave = 0f
        private set
    var butterflyX = 0f
        private set
    var butterflyY = 0f
        private set
    var wingSize = 0f
        private set
    var bank = 0f
        private set
    val actorX get() = if (active) coilX else lerp(standX, stoneX, visit.contact)
    val bottom get() = if (active) ground + size * .04f else lerp(standY, floor - .12f * width, visit.contact)
    val offsetX get() = actorX - standX
    val lift get() = standY - bottom
    val noseX get() = coilX + side * (marks.noseX + headX)
    val noseY get() = ground - marks.noseHeight + headY
    val tailX get() = coilX + side * (marks.tailX - 7f * tailWave)
    val tailY get() = ground - marks.tailHeight - 12f * tailWave

    private fun near(x: Float, y: Float) = hypot(x - butterflyX, y - butterflyY) < 70f
    fun contains(x: Float, y: Float) = offering && near(x, y)
    fun busyAt(x: Float, y: Float) = playing && !contains(x, y) &&
        (butterflyVisible && near(x, y) || hypot(x - stoneX, y - floor + width * .36f) < .44f * width)

    fun invite(): Boolean {
        if (!offering) return false
        start = seconds
        answered = true
        return true
    }

    fun advance(delta: Float) {
        val length = if (answered || seconds >= TIMEOUT) remainder else LENGTH
        visit.pose.advance(delta, length * if (baby) 1.06f else 1f)
        locate()
    }

    fun locate() {
        val t = seconds
        val r = reply
        val out = retreat
        val lift = .57f * ease(t, .76f) + .43f * ease(t - 1.13f, .81f)
        val peek = if (baby) 15f * arc(ease(t - .67f, .64f)) else 0f
        val turn = 1f - ease(t - .68f, 1.43f)
        reveal = ease(t - 1.62f, .47f) * (1f - ease(out, .37f))
        val cover = rim + size * .86f
        ground = lerp(lerp(cover, perch, lift) + peek, cover, out)
        coilX = stoneX + side * (-51f * turn + 13f * sin(t * 3f) * turn + 50f * out)
        val greet = if (answered) ease(r, .75f) * (1f - ease(r - 2f, .4f)) else 0f
        val relax = if (answered) 0f else ease(r, .92f) * (1f - out)
        val tickle = if (answered && baby) arc(ease(r - 2.98f, .49f)) else 0f
        val breathe = sin(t * 3.1f)
        val search = if (baby) -1f else cos((r - .45f) * 4.1f)
        val follow = lerp(ease(t - 1.6f, .76f) * (1f - ease(r, 1f)), search, greet)
        headX = (if (baby) 14f else if (princess) 15f else 22f) * follow + 5f * breathe * vigor
        headY = (if (baby) 2.6f else 4f) * sin(t * 3.7f) * vigor + 12f * relax +
            13f * tickle - (if (baby) 4f else 13f) * greet
        tilt = 7f * follow + 5f * breathe * vigor - 13f * tickle + 8f * relax
        tailWave = (.51f * sin(4.5f * t) + .21f * sin(t * 7f)) * vigor + .26f * greet
        butterfly(t, r)
    }

    private fun butterfly(t: Float, r: Float) {
        val hoverX = stoneX + side * (width * .67f + 14f * sin(3.2f * t))
        val hoverY = perch - .40f * size - 18f * cos(t * 4.2f)
        val rise = ease(t - 1.9f, .86f)
        butterflyX = lerp(stoneX + side * width * .32f, hoverX, rise)
        butterflyY = lerp(floor - .32f * width, hoverY, rise) - 42f * arc(rise)
        wingSize = .6f + .4f * rise
        bank = 13f * sin(5f * t) - 25f * arc(rise)
        if (r < 0f) return
        val leave = if (answered) ease(r - 3.04f, 1.08f) else ease(r, 1.53f)
        if (answered) {
            val sweep = ease(r, 1.01f)
            val nose = ease(r - 1.34f, .93f)
            val orbit = unit(r, 2.27f)
            val endX = if (baby) tailX else stoneX - side * 131f
            val endY = if (baby) tailY else perch - 144f - 43f * sin(orbit * TAU)
            butterflyX = lerp(lerp(hoverX, endX, sweep), noseX, nose)
            butterflyY = lerp(lerp(hoverY, endY, sweep) - (if (baby) 155f else 109f) * arc(sweep),
                noseY, nose) - (if (baby) 95f else 151f) * arc(nose)
            wingSize = 1f - (if (baby) .49f else .29f) * sweep - (if (baby) .09f else .29f) * nose
            bank = bank * (1f - sweep) - 25f * arc(sweep) + 32f * arc(nose)
        }
        butterflyX += side * (192f * leave + 30f * arc(leave))
        butterflyY -= leave * 157f + 48f * arc(leave)
        bank += 41f * arc(leave)
        wingSize *= 1f - leave
    }

    private fun ease(time: Float, duration: Float) = GroundGait.progress(time, duration)
    private fun unit(time: Float, duration: Float) = (time / duration).coerceIn(0f, 1f)
    private fun lerp(a: Float, b: Float, u: Float) = a + (b - a) * u
    private fun arc(u: Float) = 4f * u * (1f - u)

    companion object {
        private const val TIMEOUT = 5.20f
        private const val GREETING = 5.49f
        private const val REST = 3.06f
        private const val LENGTH = TIMEOUT + GREETING
        private const val TAU = 2f * PI.toFloat()
    }
}
