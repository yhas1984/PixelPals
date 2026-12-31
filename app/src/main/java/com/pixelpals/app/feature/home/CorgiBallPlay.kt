package com.pixelpals.app.feature.home

import com.pixelpals.app.core.visuals.FirefighterLeap

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.CorgiTurnMotion
import com.pixelpals.app.core.motion.GroundGait
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.min

/** The toy rebounds past the dog in the foreground. He runs around it and rolls it back to its slot. */
internal class CorgiBallPlay(val slotX: Float, val slotY: Float, stage: PetStage,
                             val leap: FirefighterLeap? = null) {
    private val inward: Float = if (slotX < 500f) 1f else -1f
    private val startX: Float = standX(slotX, stage)
    private val wallX: Float = if (inward > 0f) BALL_RADIUS else 1000f - BALL_RADIUS
    private val outwardSeconds: Float = abs(wallX - slotX) / 760f
    private val chase: Float = min(if (stage == PetStage.BABY) 220f else 300f,
        if (inward > 0f) 860f - startX else startX - 140f)
    private val reboundDistance: Float = abs(wallX - slotX) + chase
    private val reboundSeconds: Float = reboundDistance * 2f / 660f
    private val hit: Float = .36f
    private val bounce: Float = hit + outwardSeconds
    private val turn: Float = bounce + abs(wallX - slotX) / 660f
    private val run: Float = turn + CorgiTurnMotion.DURATION_SECONDS
    private val intercept: Float = maxOf(run + (leap?.clock?.duration ?: GroundGait.duration(chase, 520f, .8f)), bounce + reboundSeconds)
    val jumpTime: Float get() = seconds - run
    private var takeoff = false
    val jumping: Boolean get() = takeoff && seconds in run..<intercept
    private val progress: Float get() = if (jumping) checkNotNull(leap).clock.travel(jumpTime)
        else GroundGait.progress(seconds - run, intercept - run)
    private val nose: Float = intercept + CorgiTurnMotion.DURATION_SECONDS
    private val push: Float = nose + .28f
    private val follow: Float = push + .18f
    private val stop: Float = follow + GroundGait.duration(chase, 390f, 1f)
    val duration: Float = stop + .6f
    private val bounceOnTap: ToyBounce = ToyBounce(48f)

    fun tapBall(): Unit {
        if (duration - seconds >= ToyBounce.DURATION) bounceOnTap.tap()
    }
    var seconds: Float = 0f
        private set
    val isDone: Boolean get() = seconds >= duration
    private val isRunning: Boolean get() = seconds in run..<intercept || seconds in follow..<stop
    private val turnSeconds: Float get() = if (seconds < intercept) seconds - turn else seconds - intercept
    private val isTurning: Boolean get() = seconds in turn..<run || seconds in intercept..<nose
    val facingLeft: Boolean get() = (inward > 0f) xor (seconds in run..<nose) xor
        (isTurning && CorgiTurnMotion.poseAt(turnSeconds).mirrored)
    val x: Float get() {
        val travel = progress - GroundGait.progress(seconds - follow, stop - follow)
        return startX + inward * chase * travel.coerceIn(0f, 1f)
    }
    // The chase passes behind the ball. Both crossings begin and end on the same floor plane.
    val y: Float get() {
        val t: Float = progress.coerceIn(0f, 1f)
        val floor = slotY + FLOOR_OFFSET
        return floor - 4f * t * (1f - t) * min(55f, floor - 430f)
    }
    val ballX: Float get() = when {
        seconds < hit -> slotX
        seconds < bounce -> slotX - inward * 760f * (seconds - hit)
        seconds < push -> {
            val t: Float = ((seconds - bounce) / reboundSeconds).coerceIn(0f, 1f)
            wallX + inward * reboundDistance * t * (2f - t)
        }
        else -> {
            val t: Float = ((seconds - push) / (stop - push)).coerceIn(0f, 1f)
            slotX + inward * chase * (1f - t) * (1f - t)
        }
    }
    val ballY: Float get() {
        val t: Float = ((seconds - bounce) / .32f).coerceIn(0f, 1f)
        val settling: Float = ((seconds - bounce - .32f) / .16f).coerceIn(0f, 1f)
        return slotY - 4f * t * (1f - t) * 18f - 4f * settling * (1f - settling) * 4.5f - bounceOnTap.lift
    }
    val ballRotation: Float get() = (ballX - slotX) * 57.29578f / BALL_RADIUS

    fun frame(size: Float): Int = when {
        isTurning -> CorgiTurnMotion.poseAt(turnSeconds).frame
        isRunning -> CorgiGait.frameAt(if (seconds < intercept) x - startX else x - startX - inward * chase,
            size, running = seconds < intercept)
        seconds in .12f..<(hit + .12f) -> 2
        seconds in (nose + .08f)..<follow || seconds in (stop + .1f)..<(stop + .46f) -> 3
        else -> 0
    }

    fun advance(delta: Float): Unit {
        bounceOnTap.advance(delta)
        val previous = seconds
        seconds = (seconds + delta.coerceIn(0f, .1f)).coerceAtMost(duration)
        if (previous < run && seconds >= run) takeoff = leap?.ready == true
        if (previous < intercept && seconds >= intercept) leap?.close()
    }

    companion object {
        const val BALL_RADIUS: Float = 64f
        const val FLOOR_OFFSET: Float = 58f
        private const val CONTACT_GAP: Float = 152f
        fun standX(slotX: Float, stage: PetStage): Float {
            // The ball is furniture. Only the distance from the dog's centre to its nose changes.
            val gap = BALL_RADIUS + (CONTACT_GAP - BALL_RADIUS) * PetArtworkScale.growthScale(PetType.CORGI, stage)
            return slotX + if (slotX < 500f) gap else -gap
        }
    }
}
