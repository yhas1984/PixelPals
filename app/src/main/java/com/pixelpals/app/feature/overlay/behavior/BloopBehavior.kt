package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.SubpixelTravel
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * BloopBehavior — Fantasma travieso y tierno.
 *
 * Travesura en tres actos:
 * 1. PEEK: se asoma con postura pícara antes de desaparecer.
 * 2. DISAPPEAR: se deshace en una nube y reaparece en otro punto de la pantalla.
 * 3. BOO / GIGGLE / TENDER: intenta asustar con un "¡Bu!" simpático, se ríe y
 *    vuelve para pedir mimos. Tras dos intentos sin reacción prioriza la ternura.
 *
 * Un toque siempre interrumpe la travesura: huye y reaparece, igual que antes.
 * El descanso programado y el movimiento reducido se respetan mediante la API
 * de BaseBehavior; este comportamiento no añade sonidos fuertes ni pantallas.
 */
class BloopBehavior(bridge: PetViewBridge, override val random: PetRandom) : BaseBehavior(bridge, random) {

    override val resourceIds: List<Int> =
        if (PetStageRegistry.stageOf(PetType.BLOOP) == PetStage.BABY) {
            listOf(
                R.drawable.bloop_baby_2d_float,
                R.drawable.bloop_baby_2d_peek,
                R.drawable.bloop_baby_2d_boo,
                R.drawable.bloop_baby_2d_giggle,
                R.drawable.bloop_baby_2d_shy,
                R.drawable.bloop_baby_2d_tender,
                R.drawable.bloop_baby_2d_poof,
                R.drawable.bloop_baby_2d_sleep,
            )
        } else {
            listOf(
                R.drawable.bloop_adult_2d_float,
                R.drawable.bloop_adult_2d_peek,
                R.drawable.bloop_adult_2d_boo,
                R.drawable.bloop_adult_2d_giggle,
                R.drawable.bloop_adult_2d_shy,
                R.drawable.bloop_adult_2d_tender,
                R.drawable.bloop_adult_2d_poof,
                R.drawable.bloop_adult_2d_sleep,
            )
        }

    init {
        loadFramesAsync()
    }

    private var scheduledRestRequested: Boolean = false
    override fun onScheduledRestRequested(requested: Boolean) { scheduledRestRequested = requested }
    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean =
        mode == Mode.FLOAT_VISIBLE && bridge.animAlpha >= .99f &&
            (reducedMotion || kotlin.math.hypot(velX, velY) <= 1f)

    override fun advanceScheduledRestTransition(delta: Float, reducedMotion: Boolean) {
        if (!scheduledRestRequested || !reducedMotion || mode == Mode.FLOAT_VISIBLE) return
        val step: Float = if (delta.isFinite()) delta.coerceIn(0f, .05f) else 0f
        bridge.currentFrame = FRAME_FLOAT
        bridge.animRotation = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        bridge.animAlpha = (bridge.animAlpha + step / .2f).coerceAtMost(1f)
        if (bridge.animAlpha >= 1f) {
            mode = Mode.FLOAT_VISIBLE
            velX = 0f
            velY = 0f
        }
    }

    private enum class Mode { FLOAT_VISIBLE, PEEK, DISAPPEAR, BOO, GIGGLE, TENDER, ESCAPING }
    private enum class DisappearPhase { POOF_OUT, HIDDEN, POOF_IN }

    private var mode = Mode.FLOAT_VISIBLE
    private var disappearPhase = DisappearPhase.POOF_OUT
    private var modeTimer = 0f
    private var anticsCountdown = INITIAL_ANTICS_DELAY
    private var attemptsWithoutTouch = 0
    private var nextIsPrank = true
    private var escapeFrame = FRAME_GIGGLE

    private var escapeRemaining = 0f
    private var escapeTargetX = 0f
    private var escapeTargetY = 0f
    private var facingRight = true
    private val xTravel = SubpixelTravel()
    private val yTravel = SubpixelTravel()

    override fun getBaseSpeed(): Float = 85f

    private fun facingScale(stretch: Float = 1f): Float {
        val magnitude = abs(stretch)
        return if (facingRight) magnitude else -magnitude
    }

    private fun updateFacing(horizontal: Float) {
        if (horizontal > 1f) facingRight = true
        else if (horizontal < -1f) facingRight = false
    }

    private fun nextAnticsDelay(): Float =
        MIN_ANTICS_DELAY + random.nextFloat() * (MAX_ANTICS_DELAY - MIN_ANTICS_DELAY)

    private fun nextPeekDuration(): Float =
        PEEK_MIN_DURATION + random.nextFloat() * (PEEK_MAX_DURATION - PEEK_MIN_DURATION)

    private fun nextTenderDuration(): Float =
        TENDER_MIN_DURATION + random.nextFloat() * (TENDER_MAX_DURATION - TENDER_MIN_DURATION)

    /**
     * Reappearance should feel like moving to another spot. Try a few random
     * points and keep the farthest one from the previous position.
     */
    private fun teleportWithinWalls() {
        val params = bridge.getWindowParams() ?: return
        val minX = 0
        val maxX = safeMaxX()
        val minY = safeMinY()
        val maxY = safeMaxY()
        val oldX = params.x
        val oldY = params.y
        var bestX = oldX
        var bestY = oldY
        var bestDistance = -1f
        repeat(4) {
            val candidateX = if (maxX == minX) minX else random.nextInt(minX, maxX + 1)
            val candidateY = if (maxY == minY) minY else random.nextInt(minY, maxY + 1)
            val distance = kotlin.math.hypot((candidateX - oldX).toDouble(), (candidateY - oldY).toDouble())
            if (distance.toFloat() > bestDistance) {
                bestDistance = distance.toFloat()
                bestX = candidateX
                bestY = candidateY
            }
        }
        params.x = bestX
        params.y = bestY
        xTravel.reset()
        yTravel.reset()
        bridge.updateWindowLayout(params)
    }

    private fun advanceTowards(current: Int, target: Float, distance: Float, travel: SubpixelTravel): Int {
        val remaining: Float = target - current
        if (distance == 0f) return current
        if (remaining == 0f || remaining * distance <= 0f) {
            travel.reset()
            return current
        }
        if (abs(distance) >= abs(remaining)) {
            travel.reset()
            return target.roundToInt()
        }
        val destination = target.roundToInt()
        val next = current + travel.advance(distance)
        return next.coerceIn(minOf(current, destination), maxOf(current, destination))
    }

    private fun applyGhostFlight(dt: Float) {
        val params = bridge.getWindowParams() ?: return
        val minX = 0
        val maxX = safeMaxX()
        val minY = safeMinY()
        val maxY = safeMaxY()
        val softMargin = bridge.petSpriteSize * 0.9f
        if (params.x < minX + softMargin) velX = maxOf(abs(velX), 70f)
        if (params.x > maxX - softMargin) velX = -maxOf(abs(velX), 70f)
        if (params.y < minY + softMargin) velY = maxOf(abs(velY), 58f)
        if (params.y > maxY - softMargin) velY = -maxOf(abs(velY), 58f)
        val nextX: Int = advanceTowards(params.x, if (velX >= 0f) maxX.toFloat() else minX.toFloat(), velX * dt, xTravel)
        val nextY: Int = advanceTowards(params.y, if (velY >= 0f) maxY.toFloat() else minY.toFloat(), velY * dt, yTravel)
        params.x = nextX.coerceIn(minX, maxX)
        params.y = nextY.coerceIn(minY, maxY)
        if (params.x == minX || params.x == maxX) xTravel.reset()
        if (params.y == minY || params.y == maxY) yTravel.reset()
        bridge.updateWindowLayout(params)
    }

    private fun settleForRest(dt: Float) {
        val step: Float = dt.coerceIn(0f, 1f / 30f)
        val factor: Float = kotlin.math.exp(-6f * step)
        val distanceX = velX * (1f - factor) / 6f
        val distanceY = velY * (1f - factor) / 6f
        velX *= factor
        velY *= factor
        val params = bridge.getWindowParams() ?: return
        val nextX: Int = params.x + xTravel.advance(distanceX)
        val nextY: Int = params.y + yTravel.advance(distanceY)
        params.x = nextX.coerceIn(0, safeMaxX())
        params.y = nextY.coerceIn(safeMinY(), safeMaxY())
        if (params.x == 0 || params.x == safeMaxX()) xTravel.reset()
        if (params.y == safeMinY() || params.y == safeMaxY()) yTravel.reset()
        bridge.updateWindowLayout(params)
    }

    private fun cancelAnticsForRest() {
        mode = Mode.FLOAT_VISIBLE
        modeTimer = 0f
        anticsCountdown = nextAnticsDelay()
        bridge.currentFrame = FRAME_FLOAT
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        velX = 0f
        velY = 0f
    }

    private fun startPeek() {
        mode = Mode.PEEK
        modeTimer = nextPeekDuration()
        nextIsPrank = attemptsWithoutTouch < MAX_ATTEMPTED_SCARES
        bridge.currentFrame = FRAME_PEEK
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        velX = 0f
        velY = 0f
        bridge.showBubble("👀")
    }

    private fun startDisappear() {
        mode = Mode.DISAPPEAR
        disappearPhase = DisappearPhase.POOF_OUT
        modeTimer = POOF_OUT_DURATION
        bridge.currentFrame = FRAME_POOF
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        velX = 0f
        velY = 0f
        bridge.showBubble("💨")
    }

    private fun startBoo() {
        mode = Mode.BOO
        modeTimer = BOO_DURATION
        attemptsWithoutTouch++
        bridge.currentFrame = FRAME_BOO
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.showBubble("¡Bu!")
    }

    private fun startGiggle() {
        mode = Mode.GIGGLE
        modeTimer = GIGGLE_DURATION
        bridge.currentFrame = FRAME_GIGGLE
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.showBubble("✨")
    }

    private fun startTender() {
        mode = Mode.TENDER
        modeTimer = nextTenderDuration()
        bridge.currentFrame = FRAME_TENDER
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        bridge.showBubble(if (random.nextFloat() < .5f) "♡" else "✨")
    }

    private fun returnToFloat() {
        mode = Mode.FLOAT_VISIBLE
        modeTimer = 0f
        anticsCountdown = nextAnticsDelay()
        bridge.currentFrame = FRAME_FLOAT
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        velX = 0f
        velY = 0f
        decisionTimer = 0f
    }

    override fun updateIdle(dt: Float) {
        if (isLoading || frames.isEmpty()) return
        time += dt

        if (scheduledRestRequested && mode != Mode.FLOAT_VISIBLE) {
            cancelAnticsForRest()
        }

        when (mode) {
            Mode.FLOAT_VISIBLE -> {
                bridge.animAlpha = 1f
                bridge.currentFrame = FRAME_FLOAT
                bridge.animOffsetY = sin(time * 1.6f) * 14f
                bridge.animOffsetX = cos(time * 0.9f) * 7f
                bridge.animRotation = sin(time * 0.7f) * 2.5f
                updateFacing(velX)
                bridge.animScaleX = facingScale()
                bridge.animScaleY = 1f + sin(time * 1.2f) * 0.02f

                if (scheduledRestRequested) {
                    settleForRest(dt)
                    return
                }
                updateDecision(dt)
                updateFacing(velX)
                applyGhostFlight(dt)
                anticsCountdown -= dt
                if (anticsCountdown <= 0f) startPeek()
            }

            Mode.PEEK -> {
                bridge.currentFrame = FRAME_PEEK
                bridge.animAlpha = 1f
                bridge.animOffsetX = 0f
                bridge.animOffsetY = sin(time * 2.2f) * 5f
                bridge.animRotation = sin(time * 1.6f) * 2f
                bridge.animScaleX = facingScale(0.94f)
                bridge.animScaleY = 0.96f + sin(time * 2f) * 0.015f
                modeTimer -= dt
                if (modeTimer <= 0f) startDisappear()
            }

            Mode.DISAPPEAR -> {
                bridge.animOffsetX = 0f
                bridge.animOffsetY = 0f
                bridge.animRotation = 0f
                when (disappearPhase) {
                    DisappearPhase.POOF_OUT -> {
                        bridge.currentFrame = FRAME_POOF
                        val ratio = (modeTimer / POOF_OUT_DURATION).coerceIn(0f, 1f)
                        bridge.animAlpha = ratio
                        bridge.animScaleX = facingScale(0.9f + 0.1f * ratio)
                        bridge.animScaleY = 0.9f + 0.1f * ratio
                        modeTimer -= dt
                        if (modeTimer <= 0f) {
                            bridge.animAlpha = 0f
                            teleportWithinWalls()
                            disappearPhase = DisappearPhase.HIDDEN
                            modeTimer = HIDDEN_DURATION
                        }
                    }

                    DisappearPhase.HIDDEN -> {
                        bridge.animAlpha = 0f
                        bridge.currentFrame = FRAME_POOF
                        modeTimer -= dt
                        if (modeTimer <= 0f) {
                            disappearPhase = DisappearPhase.POOF_IN
                            modeTimer = POOF_IN_DURATION
                            bridge.showBubble("✨")
                        }
                    }

                    DisappearPhase.POOF_IN -> {
                        bridge.currentFrame = FRAME_POOF
                        val ratio = (modeTimer / POOF_IN_DURATION).coerceIn(0f, 1f)
                        val progress = (1f - ratio).coerceIn(0f, 1f)
                        bridge.animAlpha = progress
                        bridge.animScaleX = facingScale(0.9f + 0.1f * progress)
                        bridge.animScaleY = 0.9f + 0.1f * progress
                        modeTimer -= dt
                        if (modeTimer <= 0f) {
                            if (nextIsPrank) startBoo() else startTender()
                        }
                    }
                }
            }

            Mode.BOO -> {
                bridge.currentFrame = FRAME_BOO
                bridge.animAlpha = 1f
                val ratio = (modeTimer / BOO_DURATION).coerceIn(0f, 1f)
                val pop = sin((1f - ratio) * PI.toFloat()).coerceAtLeast(0f)
                bridge.animOffsetX = 0f
                bridge.animOffsetY = -pop * 14f
                bridge.animRotation = sin(time * 16f) * 3f
                bridge.animScaleX = facingScale(1f + pop * 0.08f)
                bridge.animScaleY = 1f + pop * 0.12f
                modeTimer -= dt
                if (modeTimer <= 0f) startGiggle()
            }

            Mode.GIGGLE -> {
                bridge.currentFrame = FRAME_GIGGLE
                bridge.animAlpha = 1f
                val ratio = (modeTimer / GIGGLE_DURATION).coerceIn(0f, 1f)
                val bounce = abs(sin((1f - ratio) * PI.toFloat() * 2f))
                bridge.animOffsetX = 0f
                bridge.animOffsetY = -bounce * 6f
                bridge.animRotation = sin(time * 18f) * 2.5f
                bridge.animScaleX = facingScale(1f + bounce * 0.03f)
                bridge.animScaleY = 1f + bounce * 0.03f
                modeTimer -= dt
                if (modeTimer <= 0f) startTender()
            }

            Mode.TENDER -> {
                bridge.currentFrame = FRAME_TENDER
                bridge.animAlpha = 1f
                bridge.animOffsetX = 0f
                bridge.animOffsetY = sin(time * 1.8f) * 8f
                bridge.animRotation = sin(time * 0.9f) * 2f
                bridge.animScaleX = facingScale()
                bridge.animScaleY = 1f + sin(time * 1.3f) * 0.02f
                modeTimer -= dt
                if (modeTimer <= 0f) returnToFloat()
            }

            Mode.ESCAPING -> {
                mode = Mode.FLOAT_VISIBLE
                bridge.animAlpha = 1f
                bridge.currentFrame = FRAME_FLOAT
                anticsCountdown = nextAnticsDelay()
                decisionTimer = 0f
            }
        }
    }

    override fun onInteract() {
        val previousMode = mode
        super.onInteract()
        mode = Mode.ESCAPING
        escapeFrame = when (previousMode) {
            Mode.BOO, Mode.GIGGLE -> FRAME_GIGGLE
            Mode.PEEK, Mode.DISAPPEAR, Mode.TENDER -> FRAME_SHY
            else -> FRAME_GIGGLE
        }
        attemptsWithoutTouch = 0
        escapeRemaining = 2.2f
        decisionTimer = 0f
        bridge.animAlpha = 1f
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        xTravel.reset()
        yTravel.reset()
        bridge.showBubble("💨")

        // Objetivo diagonal alejado, pero no pegado a una esquina extrema.
        val minX = 0f
        val maxX = safeMaxX().toFloat()
        val minY = safeMinY().toFloat()
        val maxY = safeMaxY().toFloat()

        val params = bridge.getWindowParams()
        val currX = (params?.x ?: bridge.windowX).toFloat()
        val currY = (params?.y ?: bridge.windowY).toFloat()

        val horizontalPadding = (bridge.screenWidth * 0.126f).coerceAtLeast(60f)
        val verticalPadding = (bridge.screenHeight * 0.098f).coerceAtLeast(60f)
        val midX = (minX + maxX) / 2f
        val midY = (minY + maxY) / 2f

        escapeTargetX = if (currX < midX) {
            (maxX - horizontalPadding).coerceAtLeast(minX)
        } else {
            (minX + horizontalPadding).coerceAtMost(maxX)
        }

        escapeTargetY = if (currY < midY) {
            (maxY - verticalPadding).coerceAtLeast(minY)
        } else {
            (minY + verticalPadding).coerceAtMost(maxY)
        }

        if (abs(escapeTargetX - currX) < bridge.petSpriteSize * 0.6f) {
            escapeTargetX = if (currX < midX) maxX else minX
        }
        if (abs(escapeTargetY - currY) < bridge.petSpriteSize * 0.6f) {
            escapeTargetY = if (currY < midY) maxY else minY
        }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        super.onInteract()
        mode = Mode.ESCAPING
        escapeFrame = FRAME_GIGGLE
        attemptsWithoutTouch = 0
        escapeRemaining = 1.8f
        xTravel.reset()
        yTravel.reset()
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        val params = bridge.getWindowParams()
        val currX = (params?.x ?: bridge.windowX).toFloat()
        val currY = (params?.y ?: bridge.windowY).toFloat()
        escapeTargetX = if (velocityX >= 0f) {
            safeMaxX().toFloat()
        } else {
            0f
        }
        escapeTargetY = if (velocityY >= 0f) {
            safeMaxY().toFloat()
        } else {
            safeMinY().toFloat()
        }
        if (abs(escapeTargetX - currX) < 20f) escapeTargetX = (bridge.screenWidth / 2f)
    }

    override fun updateDrag(dt: Float) {
        // Durante el drag mantenemos frame estable (sin "desaparecer").
        xTravel.reset()
        yTravel.reset()
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animAlpha = 1f
        bridge.currentFrame = FRAME_FLOAT
    }

    override fun updateFalling(dt: Float) {
        // Al soltarlo, se estabiliza y vuelve a flotación.
        bridge.animRotation = 0f
        bridge.state = PetState.IDLE
        settleIntoFloat()
    }

    override fun updateInteracting(dt: Float) {
        if (frames.isEmpty()) return
        time += dt
        interactionTimer += dt
        bridge.currentFrame = escapeFrame
        bridge.animAlpha = 1f

        val params = bridge.getWindowParams() ?: return
        val currX = params.x.toFloat()
        val currY = params.y.toFloat()

        val dx = escapeTargetX - currX
        val dy = escapeTargetY - currY
        val dist = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val headingX = (dx / dist).coerceIn(-1f, 1f)
        updateFacing(dx)

        bridge.animRotation = headingX * 8f
        bridge.animOffsetY = sin(time * 7f) * 3f
        bridge.animOffsetX = headingX * 5f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f + sin(time * 4f) * 0.015f

        // Huida rápida y muy visible hacia otra zona de la pantalla.
        val progress = ((escapeRemaining - dt * .5f) / 2.2f).coerceIn(0f, 1f)
        val speed = getBaseSpeed() * 3.055f * (0.9f + 0.4f * progress)

        val nextX: Int = advanceTowards(currX.toInt(), escapeTargetX, (dx / dist) * speed * dt, xTravel)
        val nextY: Int = advanceTowards(currY.toInt(), escapeTargetY, (dy / dist) * speed * dt, yTravel)

        val minX = 0
        val maxX = safeMaxX()
        val minY = safeMinY()
        val maxY = safeMaxY()

        params.x = nextX.coerceIn(minX, maxX)
        params.y = nextY.coerceIn(minY, maxY)
        bridge.updateWindowLayout(params)

        escapeRemaining -= dt
        if (escapeRemaining <= 0f) {
            bridge.state = PetState.IDLE
            settleIntoFloat()
        }
    }

    private fun settleIntoFloat() {
        reset()
        anticsCountdown = nextAnticsDelay()
    }

    override fun reset() {
        super.reset()
        mode = Mode.FLOAT_VISIBLE
        modeTimer = 0f
        disappearPhase = DisappearPhase.POOF_OUT
        anticsCountdown = INITIAL_ANTICS_DELAY
        attemptsWithoutTouch = 0
        nextIsPrank = true
        bridge.animAlpha = 1f
        bridge.currentFrame = FRAME_FLOAT
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animScaleX = facingScale()
        bridge.animScaleY = 1f
        xTravel.reset()
        yTravel.reset()
    }

    private companion object {
        const val FRAME_FLOAT = 0
        const val FRAME_PEEK = 1
        const val FRAME_BOO = 2
        const val FRAME_GIGGLE = 3
        const val FRAME_SHY = 4
        const val FRAME_TENDER = 5
        const val FRAME_POOF = 6
        const val FRAME_SLEEP = 7
        const val INITIAL_ANTICS_DELAY = 7f
        const val MIN_ANTICS_DELAY = 11f
        const val MAX_ANTICS_DELAY = 19f
        const val MAX_ATTEMPTED_SCARES = 2
        const val PEEK_MIN_DURATION = 1.4f
        const val PEEK_MAX_DURATION = 2.2f
        const val POOF_OUT_DURATION = 0.32f
        const val HIDDEN_DURATION = 0.55f
        const val POOF_IN_DURATION = 0.28f
        const val BOO_DURATION = 0.55f
        const val GIGGLE_DURATION = 0.85f
        const val TENDER_MIN_DURATION = 2.4f
        const val TENDER_MAX_DURATION = 3.4f
    }
}
