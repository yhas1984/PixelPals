package com.pixelpals.app.core.motion

/** Clip data copied from the production atlas spec. */
internal data class LumiMotionClip(
    val id: String,
    val frames: List<Int>,
    val loop: Boolean,
    val frameDurationSeconds: Float,
    val astralRest: Boolean = false,
) {
    val durationSeconds: Float
        get() = frames.size * frameDurationSeconds
}

/** Keep the original 1.6 s contacts. The cub and adult both ease into the next pose. */
internal fun astralRestIndex(ms: Long): Int = when {
    ms < 1360 -> 0
    ms < 1600 -> 1
    ms < 2980 -> 2
    ms < 3200 -> 3
    else -> 4
}

internal data class LumiMotionSpec(
    val clips: Map<String, LumiMotionClip>,
) {
    fun clip(id: String): LumiMotionClip? = clips[id]
}

internal enum class LumiMode {
    IDLE,
    WALK,
    TURN,
    HOP_UP,
    HOP_DOWN,
    SOCIAL,
    POUNCE,
    SLEEP,
    WAKE,
    MAGIC,
}

internal data class LumiPose(
    val x: Float,
    val y: Float,
    val frameIndex: Int,
    val mode: LumiMode,
    val facingRight: Boolean,
)

/**
 * Walk poses follow ground travel. Other clips keep their authored timings.
 */
internal class LumiMotionController(
    private val random: PetRandom,
    private val growth: Float = 1f,
) {
    private var spec = LumiMotionSpec(emptyMap())
    private var activeClipId = "idle"
    private var stateTime = 0f
    private var decisionTime = 2.2f
    private var stride = 1f
    private var walkAfterTurn = false
    private var walkDistance = 0f
    private var walkTime = 0f
    private var walkDuration = 0f
    private var directionX = 1f
    private var destination: Float? = null
    private var positionX = 0f
    private var positionY = 0f
    private var minX = 0f
    private var maxX = 1f
    private var minY = 0f
    private var maxY = 1f
    private var initialized = false
    private var nextInteractionIsMagic = false
    private var pendingInteractionClipId: String? = null
    private var wakeFrameCursor = 0
    private var wakeFrameTime = 0f

    var mode: LumiMode = LumiMode.IDLE
        private set
    val magicProgress: Float
        get() = if (mode == LumiMode.MAGIC) stateTime / (spec.clip("magic")?.durationSeconds ?: 1f) else 0f
    val socialProgress: Float
        get() = if (mode == LumiMode.SOCIAL) stateTime / (spec.clip("front_social")?.durationSeconds ?: 1f) else 0f
    val poseSeconds: Float get() = stateTime

    fun setSpec(nextSpec: LumiMotionSpec) {
        destination = null
        spec = nextSpec
        activeClipId = "idle"
        mode = LumiMode.IDLE
        stateTime = 0f
        decisionTime = 2.2f
        pendingInteractionClipId = null
        wakeFrameCursor = 0
        wakeFrameTime = 0f
    }

    fun updateViewport(
        width: Int,
        height: Int,
        drawSize: Float,
        topSystemInset: Int = 0,
        bottomSystemInset: Int = 0,
    ) {
        val halfSize = drawSize.coerceAtLeast(1f) * 0.5f
        stride = drawSize * .7f * growth
        minX = halfSize
        maxX = (width.toFloat() - halfSize).coerceAtLeast(minX)
        minY = topSystemInset.toFloat() + halfSize
        maxY = (height.toFloat() - bottomSystemInset - halfSize).coerceAtLeast(minY)
        positionX = positionX.coerceIn(minX, maxX)
        positionY = positionY.coerceIn(minY, maxY)
    }

    fun setPosition(centerX: Float, centerY: Float) {
        positionX = centerX.coerceIn(minX, maxX)
        positionY = centerY.coerceIn(minY, maxY)
        initialized = true
    }

    fun getPose(): LumiPose = LumiPose(
        x = positionX,
        y = positionY,
        frameIndex = frameForActiveClip(),
        mode = mode,
        facingRight = directionX >= 0f,
    )

    fun update(deltaSeconds: Float, shouldSleep: Boolean, waitForGame: Boolean = false): LumiPose {
        if (spec.clip(activeClipId) == null) return getPose()
        if (!initialized) {
            setPosition((minX + maxX) * 0.5f, maxY)
        }

        val dt = deltaSeconds.coerceIn(0f, MAX_STEP_SECONDS)
        when (mode) {
            LumiMode.IDLE -> {
                if (waitForGame && !shouldSleep) decisionTime += dt
                updateIdle(dt, shouldSleep)
            }
            LumiMode.WALK -> updateWalk(dt)
            LumiMode.SLEEP -> updateSleep(dt, shouldSleep)
            LumiMode.WAKE -> updateWake(dt)
            else -> updateOneShot(dt)
        }
        return getPose()
    }

    /** Starts the agreed alternating tap interaction and returns its clip id. */
    fun startInteraction(): String {
        destination = null
        if (mode == LumiMode.SLEEP || mode == LumiMode.WAKE) {
            if (pendingInteractionClipId != null) return pendingInteractionClipId!!
            val clipId = if (nextInteractionIsMagic) "magic" else "front_social"
            nextInteractionIsMagic = !nextInteractionIsMagic
            pendingInteractionClipId = clipId
            if (mode == LumiMode.SLEEP) beginWake()
            return clipId
        }
        val clipId = if (nextInteractionIsMagic) "magic" else "front_social"
        nextInteractionIsMagic = !nextInteractionIsMagic
        beginClip(clipId, if (clipId == "magic") LumiMode.MAGIC else LumiMode.SOCIAL)
        return clipId
    }

    /** Pequeña demostración de magia mientras está en reposo; no altera la alternancia de toques. */
    fun startMagicFlourish(): Boolean {
        if (mode != LumiMode.IDLE || spec.clip("magic") == null) return false
        beginClip("magic", LumiMode.MAGIC)
        return true
    }

    /** A quiet greeting preserves the user's next tap and the current heading. */
    fun startSocialGreeting(): Boolean {
        if (mode != LumiMode.IDLE || spec.clip("front_social") == null) return false
        beginClip("front_social", LumiMode.SOCIAL)
        return true
    }

    fun reset() {
        destination = null
        mode = LumiMode.IDLE
        activeClipId = "idle"
        stateTime = 0f
        pendingInteractionClipId = null
        wakeFrameCursor = 0
        wakeFrameTime = 0f
        decisionTime = 1.2f
        walkDistance = 0f
        walkTime = 0f
        positionX = positionX.coerceIn(minX, maxX)
        positionY = positionY.coerceIn(minY, maxY)
    }

    fun holdIdle(seconds: Float) {
        if (mode != LumiMode.IDLE) return
        stateTime = 0f
        decisionTime = seconds
    }

    private fun updateIdle(dt: Float, shouldSleep: Boolean) {
        stateTime += dt
        if (shouldSleep && stateTime >= decisionTime * 0.55f) {
            beginClip("sleep", LumiMode.SLEEP)
            return
        }
        if (stateTime < decisionTime) return

        when (random.nextFloat()) {
            in 0f..0.10f -> beginClip("hop_up", LumiMode.HOP_UP)
            in 0.10f..0.20f -> beginClip("pounce", LumiMode.POUNCE)
            in 0.20f..0.34f -> beginClip("turn", LumiMode.TURN)
            in 0.34f..0.78f -> startWalk()
            else -> {
                stateTime = 0f
                decisionTime = randomRange(1.4f, 3.8f)
            }
        }
    }

    /** A guided walk keeps the regular turn clip and doesn't consume the next touch. */
    fun visitSpot(fraction: Float) {
        if (mode != LumiMode.IDLE || spec.clip("walk") == null || !fraction.isFinite()) return
        val target = minX + fraction.coerceIn(0f, 1f) * (maxX - minX)
        if (kotlin.math.abs(target - positionX) < 1f) return
        destination = target
        if ((target - positionX) * directionX < 0f && spec.clip("turn") != null) {
            beginClip("turn", LumiMode.TURN)
        } else beginVisit()
    }

    fun cancelVisit() {
        if (destination == null) return
        destination = null
        if (mode == LumiMode.WALK) walkDuration = walkTime
    }

    private fun beginVisit() {
        val target = destination ?: return
        directionX = if (target > positionX) 1f else -1f
        walkDistance = 0f
        walkTime = 0f
        walkDuration = 10f
        beginClip("walk", LumiMode.WALK)
    }

    private fun updateWalk(dt: Float) {
        stateTime += dt
        walkTime += dt
        val target = destination?.coerceIn(minX, maxX)
        val end = target ?: if (directionX > 0f) maxX else minX
        val remaining = (end - positionX) * directionX
        val speed = walkSpeed()
        val ramp = .2f
        val pace = minOf(walkTime, walkDuration - walkTime + dt, ramp).coerceAtLeast(0f) / ramp
        val braking = kotlin.math.sqrt(2f * speed * remaining.coerceAtLeast(0f) / ramp)
        val step = minOf(remaining.coerceAtLeast(0f), minOf(speed * pace, braking) * dt)
        positionX += directionX * step
        walkDistance += step
        if (target != null && remaining <= step) {
            positionX = target
            destination = null
            beginClip("idle", LumiMode.IDLE)
            return
        }
        if (positionX <= minX || positionX >= maxX) {
            destination = null
            positionX = positionX.coerceIn(minX, maxX)
            beginClip("turn", LumiMode.TURN)
            return
        }
        if (walkTime >= walkDuration) {
            destination = null
            beginClip("idle", LumiMode.IDLE)
            decisionTime = randomRange(1.4f, 3.8f)
        }
    }

    private fun updateSleep(dt: Float, shouldSleep: Boolean) {
        stateTime += dt
        if (!shouldSleep) {
            beginWake()
        }
    }

    private fun beginWake() {
        val clip = spec.clip("sleep") ?: run {
            beginClip("idle", LumiMode.IDLE)
            return
        }
        val currentFrame = frameForActiveClip()
        wakeFrameCursor = clip.frames.indexOf(currentFrame).coerceAtLeast(0)
        wakeFrameTime = 0f
        activeClipId = "sleep"
        mode = LumiMode.WAKE
        stateTime = 0f
    }

    private fun updateWake(dt: Float) {
        if (spec.clip("sleep") == null) {
            pendingInteractionClipId = null
            beginClip("idle", LumiMode.IDLE)
            return
        }
        wakeFrameTime += dt
        if (wakeFrameTime < WAKE_FRAME_DURATION_SECONDS) return
        wakeFrameTime -= WAKE_FRAME_DURATION_SECONDS
        wakeFrameCursor -= 1
        if (wakeFrameCursor >= 0) return
        val interaction = pendingInteractionClipId
        pendingInteractionClipId = null
        if (interaction == null) {
            beginClip("idle", LumiMode.IDLE)
        } else {
            beginClip(interaction, if (interaction == "magic") LumiMode.MAGIC else LumiMode.SOCIAL)
        }
    }

    private fun updateOneShot(dt: Float) {
        val clip = spec.clip(activeClipId) ?: run {
            beginClip("idle", LumiMode.IDLE)
            return
        }
        stateTime += dt
        if (stateTime < clip.durationSeconds) return

        when (mode) {
            LumiMode.HOP_UP -> beginClip("hop_down", LumiMode.HOP_DOWN)
            LumiMode.TURN -> {
                directionX *= -1f
                if (destination != null) return beginVisit()
                if (walkAfterTurn) {
                    beginClip("walk", LumiMode.WALK)
                    return
                }
                beginClip("idle", LumiMode.IDLE)
                decisionTime = randomRange(1.2f, 2.8f)
            }
            LumiMode.HOP_DOWN,
            LumiMode.SOCIAL,
            LumiMode.POUNCE,
            LumiMode.MAGIC -> {
                beginClip("idle", LumiMode.IDLE)
                decisionTime = randomRange(1.2f, 3.2f)
            }
            else -> Unit
        }
    }

    private fun startWalk() {
        val heading = if (random.nextBoolean()) 1f else -1f
        walkDistance = 0f
        walkTime = 0f
        walkDuration = randomRange(2.2f, 5.2f)
        if (heading != directionX && spec.clip("turn") != null) {
            beginClip("turn", LumiMode.TURN)
            walkAfterTurn = true
        } else {
            directionX = heading
            beginClip("walk", LumiMode.WALK)
        }
    }

    private fun beginClip(clipId: String, nextMode: LumiMode) {
        walkAfterTurn = false
        if (spec.clip(clipId) == null) {
            activeClipId = "idle"
            mode = LumiMode.IDLE
            stateTime = 0f
            return
        }
        activeClipId = clipId
        mode = nextMode
        stateTime = 0f
    }

    private fun frameForActiveClip(): Int {
        val clip = spec.clip(activeClipId) ?: return 0
        if (clip.frames.isEmpty()) return 0
        if (mode == LumiMode.WAKE) return clip.frames[wakeFrameCursor.coerceIn(0, clip.frames.lastIndex)]
        if (clip.astralRest) return clip.frames[astralRestIndex((stateTime * 1000f).toLong())]
        if (clip.frames.size == 4 && clip.frameDurationSeconds == .9f) {
            if (mode == LumiMode.IDLE) return clip.frames[BodyMotion.lumiIdleFrame(stateTime)]
            if (mode == LumiMode.SOCIAL) return clip.frames[BodyMotion.lumiGreetingFrame(stateTime)]
        }
        val frame = if (mode == LumiMode.WALK)
            (GroundGait.phase(walkDistance, stride) * clip.frames.size).toInt()
        else (stateTime / clip.frameDurationSeconds).toInt()
        return clip.frames[if (clip.loop) frame % clip.frames.size else frame.coerceAtMost(clip.frames.lastIndex)]
    }

    private fun walkSpeed(): Float = ((maxX - minX) * 0.18f).coerceIn(42f, 115f)

    private fun randomRange(min: Float, max: Float): Float = min + random.nextFloat() * (max - min)

    companion object {
        private const val MAX_STEP_SECONDS = 1f / 20f
        private const val WAKE_FRAME_DURATION_SECONDS = 0.2f
    }
}
