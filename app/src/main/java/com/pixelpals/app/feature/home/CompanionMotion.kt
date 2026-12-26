package com.pixelpals.app.feature.home

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

enum class CompanionActivity { GREET, APPROACH_TOY, PLAY, APPROACH_BED, REST, WAKE, EXPLORE, OBSERVE }

/** Distance-driven gait with anticipation, braking and planted direction changes. */
class CompanionMotion(
    private val selector: CompanionIntentSelector = CompanionIntentSelector(),
    turnDurationSeconds: Float = TURN_SECONDS,
    turnCommitSeconds: Float = turnDurationSeconds / 2f,
    private val gingerPostures: Boolean = false,
    private val gingerRestArtwork: Boolean = false,
) {
    var turnDurationSeconds: Float = turnDurationSeconds
        private set
    private var turnCommitSeconds: Float = turnCommitSeconds

    /** Preserve progress on each side of the facing change when swapping turn artwork. */
    internal fun retimeTurn(duration: Float, commit: Float) {
        if (duration == turnDurationSeconds && commit == turnCommitSeconds) return
        if (isTurning) {
            turnElapsed = if (turnElapsed < turnCommitSeconds) {
                turnElapsed * commit / turnCommitSeconds
            } else {
                val span = turnDurationSeconds - turnCommitSeconds
                val progress = if (span > 0f) (turnElapsed - turnCommitSeconds) / span else 1f
                commit + progress * (duration - commit)
            }
        }
        turnDurationSeconds = duration
        turnCommitSeconds = commit
    }

    var context: CompanionIntentContext = CompanionIntentContext()
    private var destinationX: Float = 500f
    private var destinationY: Float = 650f
    private var inspectLeft: Boolean? = null
    private var pauseDuration: Float = 3f
    private var replyPauseUntil: Float = 0f
    private var pendingIntent: CompanionIntent? = null
    var x: Float = 500f
        private set
    var y: Float = 650f
        private set
    var activity: CompanionActivity = CompanionActivity.GREET
        private set
    var elapsed: Float = 0f
        private set
    // Carry the fraction lost when exposing a Float to the painters. Otherwise overnight
    // sleeps drift by minutes, or stop moving once the clock hits a hard upper bound.
    private var restFraction = 0.0

    internal fun advanceSettledRest(seconds: Float) {
        val total = elapsed.toDouble() + restFraction + seconds
        // Keep a full day of precision. The dream cloud cycles every 24 s, and
        // retaining at least 24 s prevents replaying the entrance on a multi-day rest.
        val phase = if (total >= 86_424.0) total - 86_400.0 else total
        elapsed = phase.toFloat()
        restFraction = phase - elapsed.toDouble()
    }

    private fun advanceElapsed(dt: Float) {
        if (activity == CompanionActivity.REST && elapsed >= 2.5f) advanceSettledRest(dt)
        else elapsed += dt
    }

    internal var restElapsedBeforeWake: Float = Float.POSITIVE_INFINITY
        private set
    var isFacingLeft: Boolean = false
        private set
    var distanceTravelled: Float = 0f
        private set
    var speed: Float = 0f
        private set
    var turnElapsed: Float = 0f
        private set
    var turnFromFacingLeft: Boolean = false
        private set
    var isTurning: Boolean = false
        private set
    internal var gingerPostureTransition: com.pixelpals.app.core.motion.GingerPostureMotion.Transition? = null
        private set
    internal var gingerPostureEndpoint: Int? = null
        private set
    internal val gingerPostureElapsed: Float
        get() = if (gingerPostureTransition == com.pixelpals.app.core.motion.GingerPostureMotion.Transition.STAND_UP && activity == CompanionActivity.WAKE)
            elapsed - (WAKE_SECONDS - com.pixelpals.app.core.motion.GingerPostureMotion.DURATION_SECONDS)
        else elapsed
    internal val gingerIsSeated: Boolean get() = gingerSeated
    internal val gingerPosturesEnabled: Boolean get() = gingerPostures
    internal var gingerRestStartsSeated: Boolean = true
        private set
    private var gingerSeated: Boolean = true
    private var targetFacesLeft: Boolean = false
    private var headingX: Float = 0f
    private var headingY: Float = 0f
    val isApproaching: Boolean get() = activity == CompanionActivity.APPROACH_TOY || activity == CompanionActivity.APPROACH_BED || activity == CompanionActivity.EXPLORE
    val isPreparing: Boolean get() = isApproaching && elapsed < ANTICIPATION_SECONDS

    /** Delay before the next vsync. Keep headroom below the 100 ms simulation cap. */
    internal fun quietFrameDelayMs(): Long {
        if (isTurning || speed > 0f || gingerPostureTransition != null || gingerPostureEndpoint != null) return 0L
        return when {
            activity == CompanionActivity.REST && elapsed >= 2.5f -> 80L
            activity == CompanionActivity.OBSERVE && elapsed >= .4f -> 25L
            else -> 0L
        }
    }
    fun advance(delta: Float, toyX: Float, bedX: Float, tempo: Float, bond: Int, toyY: Float = 650f, bedY: Float = 650f, toyFacesLeft: Boolean? = null): Unit {
        val dt: Float = delta.coerceIn(0f, .1f)
        advanceElapsed(dt)
        gingerPostureEndpoint = null
        val hadGingerPosture: Boolean = gingerPostureTransition != null
        if (advanceGingerPosture()) return
        if (hadGingerPosture) return
        if (context.hasBed && wakeForMovedBed(bedX, bedY)) return
        when (activity) {
            CompanionActivity.GREET -> if (elapsed >= 4f - bond.coerceIn(0, 100) * .02f) chooseNext()
            CompanionActivity.APPROACH_TOY -> if (!context.hasToy) chooseNext() else if (approach(toyX, toyY, dt, tempo)) transition(CompanionActivity.PLAY)
            CompanionActivity.PLAY -> {
                val needsTurn: Boolean = toyFacesLeft != null && toyFacesLeft != isFacingLeft
                if (gingerPostures && gingerSeated && needsTurn) {
                    gingerPostureTransition = com.pixelpals.app.core.motion.GingerPostureMotion.Transition.STAND_UP
                    elapsed = 0f
                    return
                }
                val wasTurning: Boolean = isTurning
                if (toyFacesLeft != null) updateTurn(if (toyFacesLeft) -100f else 100f, dt, tempo)
                if (wasTurning && !isTurning) elapsed = 0f
                if (gingerPostures && !gingerSeated && !isTurning) {
                    gingerPostureTransition = com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN
                    elapsed = 0f
                    return
                }
                val playSeconds: Float = if (context.shortOutings) 3.5f else 5f
                if ((!context.hasToy || elapsed >= playSeconds) && !isTurning) chooseNext()
            }
            CompanionActivity.APPROACH_BED -> if (!context.hasBed || approach(bedX, bedY, dt, tempo)) transition(CompanionActivity.REST)
            CompanionActivity.REST -> if (elapsed >= (if (context.shortOutings) 6f else 8f) / tempo.coerceAtLeast(.45f) && context.energy > 25 && !context.isUnwell) {
                pendingIntent = selector.choose(context)
                if (pendingIntent != CompanionIntent.REST) transition(CompanionActivity.WAKE) else elapsed = 2f
            }
            CompanionActivity.WAKE -> if (elapsed >= WAKE_SECONDS) beginIntent(if (context.energy <= 25 || context.isUnwell) CompanionIntent.REST else pendingIntent ?: CompanionIntent.OBSERVE)
            CompanionActivity.EXPLORE -> if (approach(destinationX, destinationY, dt, tempo)) {
                val left: Boolean? = inspectLeft
                if (left == null || !updateTurn(if (left) -100f else 100f, dt, tempo))
                    transition(CompanionActivity.OBSERVE)
            }
            CompanionActivity.OBSERVE -> if (elapsed >= maxOf(pauseDuration, replyPauseUntil)) chooseNext()
        }
    }
    /** GREET and OBSERVE share the idle clip. Keep its phase until the reply can start. */
    internal fun reserveOpeningPause(seconds: Float): Unit {
        if (seconds <= 0f || isTurning || activity != CompanionActivity.GREET && activity != CompanionActivity.OBSERVE) return
        activity = CompanionActivity.OBSERVE
        // The instinct clock is checked before motion advances by up to one more frame.
        replyPauseUntil = elapsed + seconds + .1f
    }

    fun settleWithoutMovement(shouldRest: Boolean, reduced: Boolean = false): Unit {
        val target: CompanionActivity = if (shouldRest) CompanionActivity.REST else CompanionActivity.OBSERVE
        if (activity != target) transition(target)
        if (reduced && gingerPostures) {
            gingerPostureTransition = null
            gingerSeated = true
            gingerPostureEndpoint = 0
            speed = 0f
        }
    }
    /** A completed return trip hands its heading back to the autonomous actor. */
    internal fun finishExcursion(facingLeft: Boolean, endX: Float = x, endY: Float = y): Unit {
        x = endX
        y = endY
        if (gingerPostures) gingerSeated = false
        transition(CompanionActivity.OBSERVE)
        isFacingLeft = facingLeft
        turnFromFacingLeft = facingLeft
        targetFacesLeft = facingLeft
    }
    private var scheduledRest: Boolean = false
    internal fun retainScheduledRestPose(seconds: Float) {
        if (activity == CompanionActivity.REST && seconds.isFinite() && seconds >= 0f)
            elapsed = maxOf(elapsed, seconds)
    }
    fun advanceScheduledRest(rest: Boolean, delta: Float, bedX: Float? = null, bedY: Float = 650f, tempo: Float = 1f): Boolean {
        if (rest) {
            // A clock/DND boundary must not restart an existing sleep or cut a wake pose short.
            if (!scheduledRest && activity != CompanionActivity.REST && activity != CompanionActivity.WAKE)
                transition(if (bedX != null) CompanionActivity.APPROACH_BED else CompanionActivity.REST)
            scheduledRest = true
            val dt: Float = delta.coerceIn(0f, .1f)
            advanceElapsed(dt)
            gingerPostureEndpoint = null
            val hadGingerPosture: Boolean = gingerPostureTransition != null
            if (advanceGingerPosture() || hadGingerPosture) return true
            if (bedX != null && wakeForMovedBed(bedX, bedY)) return true
            if (activity == CompanionActivity.WAKE && elapsed >= WAKE_SECONDS)
                transition(if (bedX != null) CompanionActivity.APPROACH_BED else CompanionActivity.REST)
            if (activity == CompanionActivity.APPROACH_BED &&
                (bedX == null || approach(bedX, bedY, dt, tempo))) transition(CompanionActivity.REST)
            return true
        }
        if (scheduledRest) {
            scheduledRest = false
            pendingIntent = CompanionIntent.OBSERVE
            if (activity != CompanionActivity.WAKE)
                transition(if (activity == CompanionActivity.REST) CompanionActivity.WAKE else CompanionActivity.OBSERVE)
        }
        return false
    }
    private fun wakeForMovedBed(bedX: Float, bedY: Float): Boolean {
        if (activity != CompanionActivity.REST ||
            hypot(bedX.coerceIn(140f, 860f) - x, bedY.coerceIn(430f, 680f) - y) <= .35f) return false
        pendingIntent = CompanionIntent.REST
        transition(CompanionActivity.WAKE)
        return true
    }
    /** Desktop wake keeps its position until the last wake pose has been shown. */
    fun advanceScheduledWake(delta: Float): Boolean {
        if (activity != CompanionActivity.WAKE) return false
        elapsed = (elapsed + delta.coerceIn(0f, .1f)).coerceAtMost(WAKE_SECONDS)
        gingerPostureEndpoint = null
        val hadGingerPosture: Boolean = gingerPostureTransition != null
        if (advanceGingerPosture() || hadGingerPosture) return true
        if (elapsed >= WAKE_SECONDS) {
            transition(CompanionActivity.OBSERVE)
            return false
        }
        return true
    }
    private fun chooseNext(): Unit = beginIntent(selector.choose(context))

    internal fun wakeFromVisit(): Unit {
        if (activity != CompanionActivity.REST) return
        pendingIntent = CompanionIntent.OBSERVE
        transition(CompanionActivity.WAKE)
    }

    internal fun visitSpot(fraction: Float) {
        beginIntent(CompanionIntent.EXPLORE)
        destinationX = 140f + 720f * fraction.coerceIn(0f, 1f)
    }

    internal fun inspect(target: RoomDiscovery): Unit {
        visitPoint(target.standX, target.floorY, target.facesLeft)
    }

    internal fun visitPoint(endX: Float, endY: Float, faceLeft: Boolean? = null) {
        beginIntent(CompanionIntent.EXPLORE)
        destinationX = endX
        destinationY = endY
        inspectLeft = faceLeft
    }

    internal fun cancelInspection(): Unit {
        if (inspectLeft != null && activity == CompanionActivity.EXPLORE) {
            inspectLeft = null
            destinationX = x
            destinationY = y
        }
    }
    /** A toy invitation uses the same wake poses as an autonomous outing. */
    internal fun approachToy(): Unit {
        advanceScheduledRest(false, 0f)
        if (activity == CompanionActivity.REST) transition(CompanionActivity.WAKE)
        if (activity == CompanionActivity.WAKE) pendingIntent = CompanionIntent.PLAY
        else beginIntent(CompanionIntent.PLAY)
    }

    internal fun cancelToyApproach(): Unit {
        if (activity == CompanionActivity.WAKE && pendingIntent == CompanionIntent.PLAY)
            pendingIntent = CompanionIntent.OBSERVE
        if (activity == CompanionActivity.APPROACH_TOY || activity == CompanionActivity.PLAY)
            transition(CompanionActivity.OBSERVE)
    }

    internal fun beginIntent(intent: CompanionIntent): Unit {
        pauseDuration = selector.nextPause()
        destinationX = selector.nextX()
        destinationY = selector.nextY()
        transition(when (intent) {
            CompanionIntent.PLAY -> CompanionActivity.APPROACH_TOY
            CompanionIntent.REST -> if (context.hasBed) CompanionActivity.APPROACH_BED else CompanionActivity.REST
            CompanionIntent.EXPLORE -> CompanionActivity.EXPLORE
            CompanionIntent.OBSERVE -> CompanionActivity.OBSERVE
        })
    }
    private fun transition(next: CompanionActivity): Unit {
        replyPauseUntil = 0f
        inspectLeft = null
        val previous: CompanionActivity = activity
        if (previous == CompanionActivity.REST && next == CompanionActivity.WAKE)
            restElapsedBeforeWake = elapsed
        activity = next
        restFraction = 0.0
        elapsed = 0f
        speed = 0f
        isTurning = false
        if (!gingerPostures) return
        gingerPostureEndpoint = null
        if (next == CompanionActivity.REST) gingerRestStartsSeated = gingerSeated
        if (gingerRestArtwork && next == CompanionActivity.WAKE) gingerSeated = false
        gingerPostureTransition = when {
            gingerRestArtwork && (next == CompanionActivity.REST || next == CompanionActivity.WAKE) -> null
            next == CompanionActivity.REST && !gingerSeated -> com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN
            next == CompanionActivity.WAKE && previous == CompanionActivity.REST -> com.pixelpals.app.core.motion.GingerPostureMotion.Transition.STAND_UP
            next == CompanionActivity.OBSERVE && previous != CompanionActivity.WAKE && !gingerSeated -> com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN
            next == CompanionActivity.PLAY && !gingerSeated -> com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN
            next in setOf(CompanionActivity.APPROACH_TOY, CompanionActivity.APPROACH_BED, CompanionActivity.EXPLORE) && gingerSeated -> com.pixelpals.app.core.motion.GingerPostureMotion.Transition.STAND_UP
            else -> null
        }
    }

    private fun advanceGingerPosture(): Boolean {
        if (!gingerPostures) return false
        val transition: com.pixelpals.app.core.motion.GingerPostureMotion.Transition = gingerPostureTransition ?: return false
        val seconds: Float = gingerPostureElapsed
        val pose = com.pixelpals.app.core.motion.GingerPostureMotion.poseAt(transition, seconds)
        if (!pose.finished) return true
        gingerSeated = transition == com.pixelpals.app.core.motion.GingerPostureMotion.Transition.SIT_DOWN
        gingerPostureEndpoint = if (gingerSeated) 0 else 18
        gingerPostureTransition = null
        return false
    }
    private fun updateTurn(dx: Float, dt: Float, tempo: Float): Boolean {
        if (!isTurning && abs(dx) > 3f && (dx < 0) != isFacingLeft) {
            isTurning = true
            turnFromFacingLeft = isFacingLeft
            turnElapsed = 0f
            targetFacesLeft = dx < 0
        }
        if (!isTurning) return false
        if (speed > 0f) {
            speed = (speed - 180f * tempo * dt).coerceAtLeast(0f)
            val oldX: Float = x
            val oldY: Float = y
            x = (x + headingX * speed * dt).coerceIn(140f, 860f)
            y = (y + headingY * speed * dt).coerceIn(430f, 680f)
            distanceTravelled += hypot(x - oldX, y - oldY)
            return true
        }
        turnElapsed += dt
        if (turnElapsed >= turnCommitSeconds) isFacingLeft = targetFacesLeft
        if (turnElapsed >= turnDurationSeconds) isTurning = false
        return true
    }
    private fun approach(target: Float, targetY: Float, dt: Float, tempo: Float): Boolean {
        val dx: Float = target.coerceIn(140f, 860f) - x
        val dy: Float = targetY.coerceIn(430f, 680f) - y
        val distance: Float = hypot(dx, dy)
        if (distance <= .35f) {
            distanceTravelled += distance
            x = target.coerceIn(140f, 860f)
            y = targetY.coerceIn(430f, 680f)
            speed = 0f
            return true
        }
        if (updateTurn(dx, dt, tempo) || isPreparing) return false
        val acceleration: Float = 130f * tempo.coerceIn(.3f, 2f)
        // Leave enough distance to brake after this update, even on a slow frame.
        val dv = acceleration * dt
        val desiredSpeed = minOf(85f * tempo, sqrt(dv * dv + 2f * acceleration * distance) - dv)
        speed += (desiredSpeed - speed).coerceIn(-acceleration * dt, acceleration * dt)
        val step: Float = minOf(distance, speed.coerceAtLeast(0f) * dt)
        headingX = dx / distance
        headingY = dy / distance
        x += headingX * step
        y += headingY * step
        distanceTravelled += step
        return false
    }
    companion object {
        const val WAKE_SECONDS: Float = 1.2f
        const val ANTICIPATION_SECONDS: Float = .22f
        const val TURN_SECONDS: Float = .36f
    }
}
