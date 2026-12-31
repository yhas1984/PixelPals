package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.AtlasOutfit

import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** One continuous piece of silk, from the shuttle to the last stitch at the top of the heart. */
internal class TelaLoomPlay(private val visit: SignatureVisit, outfit: AtlasOutfit?) {
    val seamstress = outfit == AtlasOutfit.SEAMSTRESS
    val clockmaker = outfit == AtlasOutfit.CLOCKMAKER
    val spot: SignatureSpot = visit.spot
    private val side: Float = spot.direction
    val baby: Boolean = visit.baby
    private val strength: Float = (visit.rhythm?.amplitude ?: 1f) * visit.accent
    val anchor: Int = TelaHomeWeb.nearestNode(500f - side * 192f, 188f)
    val shuttleX: Float = spot.x + side * spot.width * .096f
    val shuttleY: Float = spot.floor - spot.width * .462f
    val heart: SilkHeart = SilkHeart(side * if (baby) 118f else 155f)
    val active: Boolean get() = visit.phase == SignatureVisit.Phase.ACTION
    val playing: Boolean get() = active || visit.phase == SignatureVisit.Phase.BOARD || visit.phase == SignatureVisit.Phase.DISMOUNT
    val returning: Boolean get() = visit.phase == SignatureVisit.Phase.DISMOUNT
    val contact: Float get() = visit.contact
    val seconds: Float get() = visit.pose.progress * TOTAL
    private var start: Float = TIMEOUT
    val answered: Boolean get() = start < TIMEOUT
    val reply: Float get() = seconds - start
    val offering: Boolean get() = active && seconds >= OFFER && reply < 0f
    val stitch: Float get() = ((seconds - WEAVE) / STITCH_TIME).coerceIn(0f, 1f)
    val feed: Float get() = ease(seconds - PICK_UP, WEAVE - PICK_UP)
    val silk: Float get() = if (active) ease(seconds, .3f) * (1f - ease(seconds - WEAVE, .55f)) else 0f
    val rope: Float get() = when {
        returning -> contact
        active -> 1f - ease(seconds - PICK_UP, 1.24f)
        else -> contact
    }
    val shine: Float get() = if (active) 1f else if (returning) contact else 0f
    val spring: Float get() = if (answered) bounce.sag else 0f
    val lift: Float get() = if (answered) bounce.height else 0f
    val jewelY: Float get() = TelaHomeWeb.CENTER.y + spring
    // Let the fly just above the heart take off along its spoke. Never move a feeding node.
    fun flyY(point: WebPoint): Float = if (playing && point.x == TelaHomeWeb.CENTER.x)
        point.y - (point.y + 32f) * contact else point.y
    fun deflection(px: Float, py: Float): Float {
        val dx: Float = (px - 500f) / 240f
        // Stop at the mesh row just inside the upper feeding node, 192.2 units from the hub.
        val dy: Float = (py - 380f) / 190f
        return spring * (1f - dx * dx - dy * dy).coerceAtLeast(0f)
    }
    private val bounce: SilkBounce = SilkBounce(baby, strength)
    var x: Float = 0f
        private set
    var feet: Float = 0f
        private set
    var roll: Float = 0f
        private set
    var frame: Int = -1
        private set
    private fun overJewel(px: Float, py: Float): Boolean = hypot(px - TelaHomeWeb.CENTER.x, py - jewelY) <= 72f
    fun contains(px: Float, py: Float): Boolean = offering && overJewel(px, py)
    fun busyAt(px: Float, py: Float): Boolean = playing && !contains(px, py) &&
        (spot.contains(px, py) || overJewel(px, py))

    fun pluck(): Boolean {
        if (!offering) return false
        start = seconds
        return true
    }

    /** Only the wait can be shortened. Contact, flight, landing and the rewind always run in full. */
    fun advance(delta: Float) {
        visit.pose.advance(delta * (if (baby) .94f else 1f), TOTAL)
        if (reply >= (if (answered) ENCORE else REST)) visit.pose.cancel()
        if (visit.pose.active) weave()
    }

    fun place(web: TelaHomeWeb, size: Float) {
        if (active) {
            weave()
            return
        }
        frame = -1
        if (!playing) return
        val angle: Float = web.angleDegrees * PI.toFloat() / 180f
        val startX: Float = web.x - cos(angle) * size * .24f
        val startY: Float = web.y - sin(angle) * size * .24f + size * .36f
        val swing: Float = sin(PI.toFloat() * contact)
        val towards: Float = if (returning) -side else side
        x = lerp(startX, if (returning) 500f else shuttleX, contact) + towards * swing * (if (baby) 35f else 51f)
        feet = lerp(startY, if (returning) heart.y(1f) else shuttleY, contact) + swing * (if (returning) 36f else 12f)
        roll = towards * swing * 17f
        if (visit.contact < .035f) return
        val phase: Int = (visit.crossing * 5f).toInt().coerceAtMost(4)
        frame = if (returning) ASCEND[phase] else DESCEND[phase]
    }

    private fun weave() {
        val t: Float = seconds
        val pull: Float = sin(TAU * t / PICK_UP) * sin(PI.toFloat() * (t / PICK_UP).coerceAtMost(1f))
        val arc: Float = sin(PI.toFloat() * feed)
        if (answered) bounce.update(reply)
        x = lerp(shuttleX + side * pull * 32f, heart.x(stitch), feed)
        val support: Float = if (lift > 0f) -lift else deflection(x, heart.y(stitch))
        feet = lerp(shuttleY - 12f * abs(pull), heart.y(stitch), feed) - 74f * arc + support
        roll = side * (-11f * pull + 16f * arc + 11f * sin(TAU * 2f * stitch) + bounce.spin)
        frame = poseAt(t)
    }

    private fun poseAt(t: Float): Int = when {
        t < PICK_UP -> GATHER[(t * GATHER.size / PICK_UP).toInt().coerceAtMost(GATHER.lastIndex)]
        t < WEAVE -> ASCEND[((t - PICK_UP) * 4f).toInt().coerceAtMost(ASCEND.lastIndex)]
        stitch < 1f -> STITCH[(stitch * 24f).toInt() % STITCH.size]
        reply < 0f -> if (t in 7.18f..7.37f) 1 else 0
        !answered -> if (reply in .24f.. .87f) 1 else 0
        lift > 0f -> if (baby) 33 else 31
        spring > 9f -> 34
        reply in 2.10f..2.62f -> 1
        else -> 0
    }

    private fun ease(time: Float, duration: Float): Float = GroundGait.progress(time, duration)
    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        private const val TAU: Float = 2f * PI.toFloat()
        private const val PICK_UP: Float = 1.14f
        private const val WEAVE: Float = 2.52f
        private const val STITCH_TIME: Float = 3.84f
        private const val OFFER: Float = WEAVE + STITCH_TIME + .12f
        private const val TIMEOUT: Float = OFFER + 2.65f
        private const val REST: Float = 1.18f
        private const val ENCORE: Float = 2.98f
        private const val TOTAL: Float = TIMEOUT + ENCORE
        private val DESCEND: IntArray = intArrayOf(28, 20, 22, 24, 25)
        private val GATHER: IntArray = intArrayOf(25, 26, 27, 24, 25, 26)
        private val ASCEND: IntArray = intArrayOf(0, 28, 29, 30, 31)
        private val STITCH: IntArray = intArrayOf(24, 25, 26, 27, 26, 25)
    }
}

/** Both the drawing and the spider use the same pair of cubic curves on each side. */
internal class SilkHeart(private val radius: Float) {
    fun x(t: Float): Float {
        val u: Float = minOf(t, 1f - t) * 4f
        val x: Float = if (u < 1f) cubic(0f, .34f, 1f, 1f, u) else cubic(1f, 1f, .38f, 0f, u - 1f)
        return TelaHomeWeb.CENTER.x + radius * (if (t < .5f) -x else x)
    }

    fun y(t: Float): Float {
        val u: Float = minOf(t, 1f - t) * 4f
        val y: Float = if (u < 1f) cubic(-.42f, -1.02f, -.84f, -.29f, u)
            else cubic(-.29f, .23f, .64f, .98f, u - 1f)
        return TelaHomeWeb.CENTER.y + abs(radius) * y
    }

    private fun cubic(a: Float, b: Float, c: Float, d: Float, u: Float): Float {
        val v: Float = 1f - u
        return v * v * (v * a + 3f * u * b) + u * u * (3f * v * c + u * d)
    }
}

/** Positive sag stretches the silk. During ballistic flight the web can recoil independently. */
private class SilkBounce(private val baby: Boolean, strength: Float) {
    private val power: Float = strength.coerceIn(.87f, 1.08f)
    var height: Float = 0f
        private set
    var sag: Float = 0f
        private set
    var spin: Float = 0f
        private set

    fun update(t: Float) {
        val second: Boolean = baby && t >= 1.06f
        val time: Float = if (second) t - 1.06f else t
        val flight: Float = if (second) .52f else if (baby) .70f else 1.18f
        val compression: Float = if (second) .20f else .36f
        val push: Float = if (second) 21f else if (baby) 34f else 49f
        val air: Float = ((time - compression) / flight).coerceIn(0f, 1f)
        val land: Float = ((time - compression - flight) / .56f).coerceIn(0f, 1f)
        val load: Float = (time / compression).coerceIn(0f, 1f)
        sag = power * push * when {
            load < 1f -> sin(PI.toFloat() * load)
            air < 1f -> -.21f * sin(air * 4f * PI.toFloat()) * (1f - air)
            else -> .76f * sin(land * 2f * PI.toFloat()) * (1f - land)
        }
        val apex: Float = if (second) 48f else if (baby) 81f else 134f
        height = power * apex * 4f * air * (1f - air)
        spin = if (baby) (if (second) -20f else 26f) * sin(PI.toFloat() * air)
            else 360f * GroundGait.progress(air, 1f)
    }
}
