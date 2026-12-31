package com.pixelpals.app.feature.home

import com.pixelpals.app.core.motion.GroundGait
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** Dimensions in the 1000 x 760 Home canvas. The pivot stays in the saved cell. */
enum class BalanceToy(val radius: Float, val hitHeight: Float, val duration: Float, val retreat: Float) {
    ACORN(42f, 81f, 1.98f, 68f),
    TOP(59.5f, 95.7f, 2.55f, 62f);

    // Home supplies the muzzle pressure. A short desktop visit just borrows the free response.
    internal fun tilt(t: Float, direction: Float, pressure: Float = 0f): Float {
        if (t >= 1f) return 0f
        val pi = PI.toFloat()
        if (this == ACORN) return -direction * 24f * sin(4f * pi * t) * (1f - t).pow(1.3f)
        val push = pressure * (1f - t / .16f).coerceAtLeast(0f)
        return direction * 23f * (sin(8f * pi * t) * sin(pi * t) * t - push * push)
    }

    internal fun spin(t: Float, direction: Float): Float =
        if (this != TOP || t <= 0f || t >= 1f) 0f
        else direction * 14f * PI.toFloat() * (1f - (1f - t).pow(2.25f))

    internal fun visitProgress(seconds: Float): Float =
        ((seconds - .35f) / minOf(duration, 1.98f)).coerceIn(0f, 1f)

    companion object { const val FLOOR = 56f }
}

/** Only a completed approach can change the object. A blocked tap animates it in place. */
internal class BalancePlay(val toy: BalanceToy, val route: ToyRoute?, fromRight: Boolean) {
    private val direction = if (route?.facesLeft ?: fromRight) -1f else 1f
    private var leg = 0
    private var walking = route != null
    var time = if (route == null) 0f else -REACH
        private set
    val joint get() = route != null
    val posing get() = !walking && joint
    val contacted get() = time >= 0f
    val done get() = time >= toy.duration
    private val reach get() = if (walking) 0f else GroundGait.progress(time + REACH, REACH)
    private val release get() = (time / .40f).coerceIn(0f, 1f).let { it * (2f - it) }
    val stepBack get() = if (route == null) 0f else abs(route.end.x - route.contact.x) * release
    val dx: Float get() = if (route == null) 0f else
        (route.contact.x - route.stand.x) * reach + (route.end.x - route.contact.x) * release
    val dy: Float get() = if (route == null) 0f else
        (route.contact.y - route.stand.y) * (reach - release)
    private val progress get() = (time / toy.duration).coerceIn(0f, 1f)
    val spin: Float get() = toy.spin(progress, direction)
    val tilt: Float get() = if (walking) 0f else toy.tilt(progress, direction, if (joint) reach else 0f)

    /** The head follows the tip only after the paws have landed. Both directions use local rig coordinates. */
    val attention: Float get() {
        if (!posing || time <= .4f || done) return 0f
        val weight = GroundGait.progress(time - .4f, .16f) * GroundGait.progress(toy.duration - time, .24f)
        return (.45f - direction * tilt / 24f).coerceIn(-1f, 1f) * weight
    }

    fun begin(motion: CompanionMotion) {
        if (route != null) visit(motion, route)
    }

    private fun visit(motion: CompanionMotion, path: ToyRoute) {
        val point = path.steps[leg]
        motion.visitPoint(point.x, point.y, if (leg == path.steps.lastIndex) path.facesLeft else null)
    }

    fun advance(seconds: Float, motion: CompanionMotion, tempo: Float): Boolean {
        if (done) return true
        if (walking && route != null) {
            motion.advance(seconds, 500f, 500f, tempo, 0)
            if (motion.activity != CompanionActivity.OBSERVE || motion.isTurning) return false
            if (++leg < route.steps.size) visit(motion, route) else walking = false
            return false
        }
        settle(seconds)
        if (done && route != null) motion.finishExcursion(route.facesLeft, route.end.x, route.end.y)
        return done
    }

    /** Preserve one frame of actual contact even if a slow frame straddled zero. */
    fun settle(seconds: Float) {
        val next = time + seconds.coerceIn(0f, .1f)
        time = if (time < 0f && next >= 0f) 0f else next.coerceAtMost(toy.duration)
    }

    fun interrupt(motion: CompanionMotion) {
        if (route == null) return
        if (walking) motion.finishExcursion(motion.isFacingLeft)
        else motion.finishExcursion(route.facesLeft, motion.x + dx, (motion.y + dy).coerceIn(430f, 680f))
    }

    private companion object { const val REACH = .32f }
}

