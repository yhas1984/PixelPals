package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.visuals.FirefighterLeap

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.visuals.CorgiIdle

import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.R
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.CorgiGait
import com.pixelpals.app.core.motion.CorgiExpression
import com.pixelpals.app.feature.home.RoutineStep
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.CorgiTemperament
import com.pixelpals.app.core.stage.PetStage
import kotlin.math.abs
import kotlin.math.sin
import com.pixelpals.app.core.motion.CorgiPostureMotion
import com.pixelpals.app.core.motion.CorgiTurnMotion
import com.pixelpals.app.core.visuals.PetStageVisuals

/** Grounded dog behavior: walking, sniffing, digging, play bows and zoomies. */
class CorgiBehavior(
    bridge: PetViewBridge,
    override val random: PetRandom,
) : BaseBehavior(bridge, random) {
    private val gaitSize = bridge.petSpriteSize * PetArtworkScale.growthScale(PetType.CORGI, bridge.petStage)

    override fun getFrameCameraScale(index: Int): Float = com.pixelpals.app.core.motion.CorgiArtworkScale.originalFrame(index)
    override val frameGround: Float = com.pixelpals.app.core.motion.CorgiArtworkScale.ORIGINAL_GROUND
    override val preloadAllFrames: Boolean = true
    override val resourceIds = listOf(
        R.drawable.corgi_0,
        R.drawable.corgi_1,
        R.drawable.corgi_2,
        R.drawable.corgi_3,
        R.drawable.corgi_4,
        R.drawable.corgi_5,
        R.drawable.corgi_6,
        R.drawable.corgi_7,
        R.drawable.corgi_8,
        R.drawable.corgi_9,
        R.drawable.corgi_10,
        R.drawable.corgi_11,
        R.drawable.corgi_12,
        R.drawable.corgi_13,
    )

    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean =
        mode == Mode.REST || mode == Mode.ALERT || (reducedMotion && mode == Mode.WALK)

    private enum class Mode {
        WALK,
        ALERT,
        LOOK,
        SNIFF,
        DIG,
        PLAY_BOW,
        REST,
        SIT_DOWN,
        STAND_UP,
        TURN,
    }

    private var mode = Mode.WALK
    internal val isBowing: Boolean get() = mode == Mode.PLAY_BOW && bridge.state == PetState.IDLE
    internal val awakeFirefighter: Boolean
        get() = firefighterReverse != null && bridge.petStage == PetStage.ADULT && mode != Mode.REST
    private var modeTimer = 0f
    private val temperament: CorgiTemperament = CorgiTemperament(bridge.petStage, random)
    private val idle: CorgiIdle = CorgiIdle(bridge.petStage)
    private var modeDuration: Float = temperament.nextWalkSeconds()
    private var remainingWalk: Float = 0f
    private var greetAfterWalk: CorgiExpression? = null
    private var reducedMotionEnabled: Boolean = false
    private var lookOnTouch: Boolean = true
    private var bracing: Boolean = false
    private var landing: Boolean = false
    private var showingLook: Boolean = false
    private var walkDirection = 1f
    private var currentSpeed = 0f
    private var gaitDistance = 0f
    private val walkTravel: com.pixelpals.app.core.motion.SubpixelTravel = com.pixelpals.app.core.motion.SubpixelTravel()
    private var edgeTurnRemaining: Float = 0f
    private var turnTimer: Float = 0f
    private var turnStartDirection: Float = 1f
    private var hasFoundBone = false
    private var leap: FirefighterLeap? = null
    private var leapTime = -1f
    private val bowFrame: Int get() = if (firefighterReverse != null) 2 else CorgiExpression.bowFrame(bridge.petStage)
    private var isZooming = false
    private var zoomStartX = 0
    private var zoomEndX = 0
    private var zoomTurnSeconds = 0f
    private var zoomStartDirection = 1f
    private var zoomDirection = 1f
    private var pendingAction: Mode? = null
    private var pendingActionDuration: Float = 0f
    private var postureTimer: Float = 0f
    private var restDurationAfterSit: Float = 2.2f
    private var postureTransition: CorgiPostureMotion.Transition? = null
    private val hasPostureArtwork: Boolean = hasOptionalPostureArtwork()
    private val hasTurnArtwork: Boolean get() = spriteFrameRects.size == 23

    init {
        if (hasPostureArtwork) loadSpriteSheetAssetAsync(POSTURE_ATLAS_PATH) else loadFramesAsync()
    }

    override val isSeatedForScheduledRest: Boolean
        get() = hasPostureArtwork && mode == Mode.REST

    override fun advanceScheduledRestTransition(delta: Float, reducedMotion: Boolean) {
        reducedMotionEnabled = reducedMotion
        if (reducedMotion) {
            greetAfterWalk = null
            pendingAction = null
            pendingActionDuration = 0f
        }
        if (reducedMotion && (mode == Mode.LOOK || mode == Mode.PLAY_BOW || mode == Mode.SNIFF || mode == Mode.DIG)) {
            changeMode(Mode.ALERT, ACTION_PLANT_SECONDS)
            bridge.currentFrame = FRAME_ALERT
        }
        if (reducedMotion && isZooming) {
            cancelZoomie()
            bridge.state = PetState.IDLE
            changeMode(Mode.ALERT, ACTION_PLANT_SECONDS)
            bridge.currentFrame = FRAME_ALERT
        }
        if (reducedMotion && mode == Mode.TURN) {
            turnTimer = CorgiTurnMotion.DURATION_SECONDS
            applyTurnFrame()
        }
        if (!hasPostureArtwork || postureTransition == null) return
        if (reducedMotion) {
            postureTimer = CorgiPostureMotion.DURATION_SECONDS
            applyPostureFrame()
        }
    }

    override fun onScheduledWakeCompleted() {
        pendingAction = null
        pendingActionDuration = 0f
        postureTransition = null
        postureTimer = 0f
        mode = Mode.ALERT
        modeTimer = 0f
        modeDuration = ACTION_PLANT_SECONDS
        clearTransforms()
        stopOnGround()
        bridge.currentFrame = FRAME_ALERT
    }

    override fun updateIdle(dt: Float) {
        if (isLoading || (!hasPostureArtwork && frames.isEmpty()) ||
            (hasPostureArtwork && spriteFrameRects.isEmpty())) return
        time += dt
        modeTimer += dt
        when (mode) {
            Mode.WALK -> updateWalk(dt)
            Mode.ALERT -> updateAlert()
            Mode.LOOK -> updateLook()
            Mode.SNIFF -> updateSniff()
            Mode.DIG -> updateDig()
            Mode.PLAY_BOW -> updatePlayBow()
            Mode.REST -> updateRest()
            Mode.SIT_DOWN, Mode.STAND_UP -> {
                postureTimer += dt
                applyPostureFrame()
            }
            Mode.TURN -> {
                turnTimer += dt
                applyTurnFrame()
            }
        }
    }

    private fun updateWalk(dt: Float) {
        val params = bridge.stepPosition() ?: return
        val maxX = maxWindowX()
        if (edgeTurnRemaining > 0f) {
            edgeTurnRemaining = (edgeTurnRemaining - dt).coerceAtLeast(0f)
            bridge.currentFrame = FRAME_ALERT
            return
        }
        val target = routine?.takeIf { it.current == RoutineStep.WALK }?.let { (it.destination * maxX).toInt() }
        val edgeDistance = if (target != null) abs(target - params.x).toFloat()
            else if (walkDirection > 0) (maxX - params.x).toFloat() else params.x.toFloat()
        val brakingSpeed: Float = kotlin.math.sqrt(2f * bridge.petSpriteSize * 1.9f * (edgeDistance + 1f))
        val actionBrakingSpeed: Float = (modeDuration - modeTimer).coerceAtLeast(0f) * bridge.petSpriteSize * 1.9f
        val targetSpeed = minOf(bridge.petSpriteSize * 0.58f * moodSpeedMultiplier(), brakingSpeed, actionBrakingSpeed)
        currentSpeed = approach(currentSpeed, targetSpeed, bridge.petSpriteSize * 1.9f * dt)
        val previousX = params.x
        val stepX = params.x + walkTravel.advance(walkDirection * currentSpeed * dt)
        val arrived = target != null && (target - stepX) * walkDirection <= 0f
        val proposedX = if (arrived && target != null) target else stepX
        val shouldReverse = CorgiEdgeMotion.shouldReverse(
            positionX = params.x,
            proposedX = proposedX,
            maxX = maxX,
            direction = walkDirection,
        )
        params.x = proposedX.coerceIn(0, maxX)
        if (shouldReverse && !hasTurnArtwork) {
            walkDirection *= -1f
            currentSpeed = 0f
            edgeTurnRemaining = .28f
            walkTravel.reset()
        }
        params.y = groundY()
        bridge.updateWindowLayout(params)

        gaitDistance += abs(params.x - previousX)
        if (shouldReverse && hasTurnArtwork) {
            startEdgeTurn()
            return
        }
        bridge.currentFrame = if (edgeTurnRemaining > 0f) FRAME_ALERT
            else CorgiGait.frameAt(gaitDistance, gaitSize)
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f

        if (arrived || modeTimer >= modeDuration) chooseDogAction()
    }

    private fun startEdgeTurn() {
        remainingWalk = (modeDuration - modeTimer).coerceAtLeast(0f)
        mode = Mode.TURN
        modeTimer = 0f
        turnTimer = 0f
        turnStartDirection = walkDirection
        edgeTurnRemaining = 0f
        walkTravel.reset()
        applyTurnFrame()
    }

    private fun applyTurnFrame() {
        stopOnGround()
        val pose: CorgiTurnMotion.Pose = CorgiTurnMotion.poseAt(turnTimer)
        clearTransforms()
        bridge.currentFrame = pose.frame
        bridge.animScaleX = turnStartDirection * if (pose.mirrored) -1f else 1f
        if (pose.finished) {
            walkDirection = -turnStartDirection
            // Turning at a wall must not restart the entire outing on narrow screens.
            if (remainingWalk > 0f) startWalk(remainingWalk, greetAfterWalk) else chooseDogAction()
        }
    }

    private fun cancelTurn() {
        if (mode != Mode.TURN) return
        // Keep the visible side when an input interrupts a partly completed
        // turn. Never resume an obsolete pivot after dragging or affection.
        walkDirection = turnStartDirection * if (CorgiTurnMotion.poseAt(turnTimer).mirrored) -1f else 1f
        startWalk()
        bridge.currentFrame = FRAME_ALERT
    }

    private fun updateAlert() {
        stopOnGround()
        bridge.currentFrame = FRAME_ALERT
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        if (modeTimer >= modeDuration) {
            val action: Mode? = pendingAction
            if (action == null) {
                if (bridge.waitingForGame) return
                if (!startRoutineStep()) startWalk()
            } else {
                pendingAction = null
                val duration = pendingActionDuration
                pendingActionDuration = 0f
                changeMode(action, duration)
            }
        }
    }

    private val discovery by lazy { com.pixelpals.app.feature.home.BomberoDiscovery() }

    override fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {
        if (firefighterReverse != null && frameIndex == FRAME_BONE) {
            discovery.draw(canvas, 0f, (2f * frameGround - 1f) * halfSize,
                2f * halfSize, if (reducedMotionEnabled) 1f else modeTimer - 1.65f)
        }
    }

    override fun alternateHit(frame: Int, x: Int, y: Int): Boolean? {
        if (leapTime >= 0f) return leap?.hit(leapTime, x, y)
        return if (bridge.renderScaleX < 0f && useFarSide()) firefighterReverse?.hit(frame, x, y) else null
    }

    private fun useFarSide(): Boolean = firefighterReverse != null && needPose == null &&
        bridge.state != PetState.DRAGGING && bridge.state != PetState.FALLING && !bracing && !landing

    override fun drawAtlasCell(canvas: Canvas, atlas: Bitmap, source: Rect, cell: RectF, index: Int) {
        val jump = leap
        if (jump != null && leapTime >= 0f) {
            jump.draw(canvas, paint, cell, leapTime, true)
            return
        }
        if (bridge.renderScaleX < 0f && useFarSide() &&
            firefighterReverse?.drawReverse(canvas, paint, cell, index) == true) return
        val handling: String? = when {
            bridge.state == PetState.DRAGGING || bridge.state == PetState.FALLING -> "carry"
            bracing && bridge.state == PetState.INTERACTING -> "brace"
            landing && mode == Mode.ALERT && bridge.state == PetState.IDLE -> "land"
            else -> null
        }
        if (handling != null && !reducedMotionEnabled && canPlay()) {
            val elapsed: Float = when (handling) {
                "carry" -> carry.seconds
                "brace" -> interactionTimer
                else -> modeTimer
            }
            val joints = bodyLanguage
            if (joints?.prepare(index, elapsed, bridge.petStatus.energy, bridge.petStatus.bond, handling, carry.suspension) == true) {
                joints.draw(canvas, cell, paint)
                return
            }
        }
        needPose?.let { signal ->
            val actor = bodyLanguage
            if (actor?.prepare(index, signal.jointTime, bridge.petStatus.energy, bridge.petStatus.bond, signal.gesture) == true)
                actor.draw(canvas, cell, paint)
            else super.drawAtlasCell(canvas, atlas, source, cell, index)
            return
        }
        val seconds: Float? = when {
            bridge.state == PetState.INTERACTING && showingLook && !isZooming && index == 22 -> interactionTimer - .3f
            bridge.state != PetState.IDLE -> null
            mode == Mode.LOOK && index == 22 -> modeTimer - .3f
            isBowing && index == bowFrame -> modeTimer
            mode == Mode.ALERT && index == FRAME_ALERT -> modeTimer
            else -> null
        }
        val body = bodyLanguage
        if (body != null && seconds != null && !reducedMotionEnabled && canPlay() &&
            body.prepare(index, seconds, bridge.petStatus.energy, bridge.petStatus.bond,
                when {
                    isBowing -> "bow"
                    mode == Mode.ALERT && (reactions?.isCuddling == true || reactions?.isWagging == true) -> "wag"
                    mode == Mode.ALERT && pendingAction == Mode.PLAY_BOW -> "launch"
                    else -> null
                })) {
            body.draw(canvas, cell, paint)
            return
        }
        if (mode == Mode.ALERT && index == FRAME_ALERT && bridge.state == PetState.IDLE &&
            !reducedMotionEnabled && canPlay()) {
            idle.draw(canvas, cell, modeTimer) { canvas.drawBitmap(atlas, source, cell, paint) }
        } else super.drawAtlasCell(canvas, atlas, source, cell, index)
    }

    private fun updateLook(): Unit {
        stopOnGround()
        bridge.currentFrame = CorgiExpression.LOOK.frameAt(modeTimer)
        if (modeTimer >= modeDuration) {
            // Hold the final planted pose for a wag and one ear twitch.
            if (canPlay() && !reducedMotionEnabled) changeMode(Mode.ALERT, 1.75f) else startWalk()
        }
    }

    private fun updateSniff() {
        stopOnGround()
        bridge.currentFrame = FRAME_SNIFF
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetY = abs(sin(modeTimer * 8f)) * 1.5f
        bridge.animRotation = walkDirection * sin(modeTimer * 7f) * 2f
        if (modeTimer >= modeDuration) {
            if (bridge.waitingForGame) {
                changeMode(Mode.ALERT, ACTION_PLANT_SECONDS)
                return
            }
            if (startRoutineStep()) return
            if (canPlay() && random.nextFloat() < 0.58f) changeMode(Mode.DIG, 2.7f) else startWalk()
        }
    }

    private fun updateDig() {
        stopOnGround()
        if (modeTimer < 1.65f) {
            bridge.currentFrame = FRAME_DIG
            bridge.animOffsetX = walkDirection * sin(modeTimer * 22f) * 3f
        } else {
            bridge.currentFrame = FRAME_BONE
            bridge.animOffsetX = 0f
            if (!hasFoundBone) {
                hasFoundBone = true
                bridge.showBubble("🦴!")
            }
        }
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        if (modeTimer >= modeDuration) changeMode(Mode.REST, 1.4f)
    }

    private fun updatePlayBow() {
        stopOnGround()
        bridge.currentFrame = bowFrame
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f
        if (modeTimer >= modeDuration) {
            if (startRoutineStep()) return
            if (hasTurnArtwork && canPlay()) changeMode(Mode.LOOK, CorgiExpression.LOOK.durationSeconds)
            else startWalk()
        }
    }

    private fun updateRest() {
        stopOnGround()
        bridge.currentFrame = if (hasPostureArtwork) CorgiPostureMotion.restingFrame(modeTimer)
            else if ((modeTimer / 0.72f).toInt() % 2 == 0) FRAME_REST else FRAME_REST_BLINK
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f
        if (modeTimer >= modeDuration) startStandUpIfNeeded()
    }

    private fun canPlay(): Boolean = !bridge.needsQuiet

    internal override val toyProgress: Float?
        get() = when {
            mode == Mode.WALK && routine?.answeringToy == true -> .8f - .25f * (modeTimer / modeDuration).coerceIn(0f, 1f)
            mode == Mode.PLAY_BOW && routine?.current == RoutineStep.PLAY -> modeTimer / modeDuration
            else -> null
        }

    private fun startRoutineStep(): Boolean {
        if (!canPlay() || reducedMotionEnabled || !hasTurnArtwork) return false
        when (nextRoutineStep()) {
            RoutineStep.WALK -> {
                val distance = requireNotNull(routine).destination * maxWindowX() - (bridge.getWindowParams()?.x ?: 0)
                val seconds = abs(distance) / (bridge.petSpriteSize * .58f * moodSpeedMultiplier()) + .7f
                startWalk(seconds.coerceIn(.75f, 10f))
                if (distance * walkDirection < 0f) startEdgeTurn()
            }
            RoutineStep.INSPECT -> beginActionAfterPlant(Mode.SNIFF, 1.4f)
            RoutineStep.PLAY -> beginActionAfterPlant(Mode.PLAY_BOW, 1.45f)
            RoutineStep.CONNECT -> beginActionAfterPlant(Mode.LOOK, CorgiExpression.LOOK.durationSeconds)
            RoutineStep.SETTLE -> beginActionAfterPlant(Mode.REST, 3.2f)
            null -> return false
        }
        return true
    }

    internal override val canSignal: Boolean get() = hasTurnArtwork && mode == Mode.ALERT && bodyLanguage != null

    /** Brake normally and plant the paws. The view claims the encounter only once alert. */
    internal fun prepareForResponse(): Unit {
        if (mode != Mode.WALK || greetAfterWalk != null || bodyLanguage == null || !canInvite ||
            reducedMotionEnabled || !canPlay() || routine?.blocksAmbient == true) return
        greetAfterWalk = CorgiExpression.LOOK
        modeDuration = minOf(modeDuration, modeTimer + .4f)
    }

    override val canInvite: Boolean
        get() = hasTurnArtwork && (mode == Mode.WALK ||
            (mode == Mode.ALERT && (pendingAction == null || pendingAction == Mode.LOOK)))

    internal override fun onContextPose(pose: com.pixelpals.app.feature.home.ContextPose): Unit {
        val moment: BondMoment = pose.dogMoment ?: return
        if (!canInvite || reducedMotionEnabled || !canPlay()) return
        if (pose == com.pixelpals.app.feature.home.ContextPose.INVITE && mode == Mode.ALERT) {
            val x: Float = (bridge.getWindowParams()?.x ?: 0) / maxWindowX().coerceAtLeast(1).toFloat()
            val target: Float? = reactions?.destination(x, favoriteSpot)
            if (target != null) {
                val distance: Float = (target - x) * maxWindowX()
                val duration: Float = abs(distance) / (bridge.petSpriteSize * .58f * moodSpeedMultiplier()) + .3f
                startWalk(duration.coerceIn(.6f, 1.65f), CorgiExpression.INVITE)
                if (distance * walkDirection < 0f) startEdgeTurn()
                return
            }
        }
        if (pose == com.pixelpals.app.feature.home.ContextPose.WAG && mode == Mode.ALERT) {
            pendingAction = null
            changeMode(Mode.ALERT, 1.65f)
        } else onBondMoment(moment)
    }

    override fun onBondMoment(moment: BondMoment): Unit {
        if (!hasTurnArtwork || !canPlay() || reducedMotionEnabled) return
        if (mode == Mode.ALERT && (pendingAction == null || pendingAction == Mode.LOOK)) {
            greetAfterWalk = moment.corgiPose(temperament)
            chooseDogAction()
        } else if (mode == Mode.WALK) {
            greetAfterWalk = moment.corgiPose(temperament)
            modeDuration = minOf(modeDuration, modeTimer + .4f)
        }
    }

    private fun chooseDogAction(): Unit {
        val greeting: CorgiExpression? = greetAfterWalk
        greetAfterWalk = null
        if (!canPlay()) {
            beginActionAfterPlant(Mode.REST, 4.5f)
            return
        }
        if (greeting == null && startRoutineStep()) return
        when (greeting ?: temperament.nextExpression(bridge.petStatus.bond)) {
            CorgiExpression.LOOK -> if (hasTurnArtwork) beginActionAfterPlant(Mode.LOOK, CorgiExpression.LOOK.durationSeconds)
                else beginActionAfterPlant(Mode.ALERT, .8f)
            CorgiExpression.SNIFF -> beginActionAfterPlant(Mode.SNIFF, if (bridge.petStage == PetStage.BABY) 1f else 1.55f)
            CorgiExpression.INVITE -> beginActionAfterPlant(Mode.PLAY_BOW, if (bridge.petStage == PetStage.BABY) .65f else .9f)
            CorgiExpression.BLINK -> beginActionAfterPlant(Mode.REST, if (bridge.petStage == PetStage.BABY) 2.6f else 3.4f)
        }
    }

    private fun beginActionAfterPlant(action: Mode, duration: Float) {
        pendingAction = action
        pendingActionDuration = duration
        changeMode(Mode.ALERT, ACTION_PLANT_SECONDS)
        // Replace the last gait frame immediately; the first planted draw must
        // not briefly show a lifted paw while the transition timer starts.
        bridge.currentFrame = FRAME_ALERT
    }

    private fun startSitDown(duration: Float) {
        mode = Mode.SIT_DOWN
        modeTimer = 0f
        postureTimer = 0f
        restDurationAfterSit = duration
        postureTransition = CorgiPostureMotion.Transition.SIT_DOWN
        clearTransforms()
        stopOnGround()
        applyPostureFrame()
    }

    private fun startStandUp() {
        mode = Mode.STAND_UP
        modeTimer = 0f
        postureTimer = 0f
        postureTransition = CorgiPostureMotion.Transition.STAND_UP
        clearTransforms()
        stopOnGround()
        applyPostureFrame()
    }

    private fun startStandUpIfNeeded() {
        if (hasPostureArtwork) startStandUp() else startWalk()
    }

    private fun applyPostureFrame() {
        val transition: CorgiPostureMotion.Transition = postureTransition ?: return
        stopOnGround()
        val pose: CorgiPostureMotion.Pose = CorgiPostureMotion.poseAt(transition, postureTimer)
        bridge.currentFrame = pose.frame
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f
        if (!pose.finished) return
        postureTransition = null
        postureTimer = 0f
        modeTimer = 0f
        if (transition == CorgiPostureMotion.Transition.SIT_DOWN) {
            mode = Mode.REST
            modeDuration = restDurationAfterSit
            bridge.currentFrame = CorgiPostureMotion.restingFrame(0f)
        } else {
            startWalk()
        }
    }

    private fun cancelPostureTransition() {
        val wasTransitioning: Boolean = postureTransition != null
        postureTransition = null
        postureTimer = 0f
        if (wasTransitioning && (mode == Mode.SIT_DOWN || mode == Mode.STAND_UP)) startWalk()
    }

    private fun hasOptionalPostureArtwork(): Boolean {
        val context = (bridge as? android.view.View)?.context ?: return false
        return try {
            context.assets.open(postureAtlasPath()).use { true }
        } catch (_: Exception) {
            false
        }
    }

    private fun postureAtlasPath(): String {
        val petType = bridge.petType ?: return POSTURE_ATLAS_PATH
        return PetStageVisuals.stageAssetPath(petType, bridge.petStage, POSTURE_ATLAS_PATH)
    }

    private fun startWalk(duration: Float = temperament.nextWalkSeconds(), greeting: CorgiExpression? = null) {
        greetAfterWalk = greeting
        pendingAction = null
        pendingActionDuration = 0f
        changeMode(Mode.WALK, duration)
        currentSpeed = 0f
        gaitDistance = 0f
        walkTravel.reset()
        edgeTurnRemaining = 0f
        turnTimer = 0f
        clearTransforms()
    }

    private fun changeMode(nextMode: Mode, duration: Float) {
        landing = false
        if (nextMode == Mode.REST && hasPostureArtwork) {
            startSitDown(duration)
            return
        }
        mode = nextMode
        modeTimer = 0f
        modeDuration = duration
        hasFoundBone = false
        clearTransforms()
    }

    private fun stopOnGround() {
        currentSpeed = 0f
        val params = bridge.stepPosition() ?: return
        params.x = params.x.coerceIn(0, maxWindowX())
        params.y = groundY()
        bridge.updateWindowLayout(params)
    }

    private fun groundY(): Int = bridge.groundY.coerceAtLeast(50)

    private fun maxWindowX(): Int = (bridge.screenWidth - bridge.petSpriteSize).coerceAtLeast(0)

    private fun clearTransforms() {
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
    }

    override fun onHold() {
        cancelTurn()
        cancelZoomie()
        cancelPostureTransition()
        pendingAction = null
        pendingActionDuration = 0f
        bracing = true
        changeMode(Mode.ALERT, .5f)
        interactionTimer = 0f
        bridge.currentFrame = FRAME_ALERT
        bridge.playHaptic(18)
    }

    override fun onHoldReleased() {
        if (!bracing) return
        bracing = false
        if (bridge.state == PetState.INTERACTING) bridge.state = PetState.IDLE
    }

    override fun onInteract() {
        bracing = false
        greetAfterWalk = null
        cancelTurn()
        cancelZoomie()
        super.onInteract()
        pendingAction = null
        pendingActionDuration = 0f
        cancelPostureTransition()
        interactionTimer = 0f
        currentSpeed = 0f
        clearTransforms()
        showingLook = hasTurnArtwork && (lookOnTouch || !canPlay())
        lookOnTouch = !showingLook
        bridge.showBubble(if (showingLook) "💛" else "✨🐾")
        bridge.playHaptic(30)
    }

    override fun updateInteracting(dt: Float) {
        if (bracing) {
            interactionTimer += dt
            return
        }
        if (isZooming) {
            updateZoomie(dt)
            return
        }
        interactionTimer += dt
        stopOnGround()
        if (showingLook || reducedMotionEnabled) {
            clearTransforms()
            bridge.currentFrame = if (reducedMotionEnabled) FRAME_ALERT else CorgiExpression.LOOK.frameAt(interactionTimer)
            if (interactionTimer >= CorgiExpression.LOOK.durationSeconds) {
                bridge.state = PetState.IDLE
                startWalk()
            }
            return
        }
        bridge.currentFrame = FRAME_BELLY_RUB
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animRotation = sin(interactionTimer * 8f) * 7f
        bridge.animOffsetY = -abs(sin(interactionTimer * 8f)) * 2f
        if (interactionTimer >= 1.35f) {
            bridge.state = PetState.IDLE
            startWalk()
        }
    }

    private fun updateZoomie(dt: Float) {
        interactionTimer += dt.coerceAtLeast(0f)
        if (interactionTimer < zoomTurnSeconds) {
            val pose = CorgiTurnMotion.poseAt(interactionTimer)
            stopOnGround()
            clearTransforms()
            bridge.currentFrame = pose.frame
            bridge.animScaleX = zoomStartDirection * if (pose.mirrored) -1f else 1f
            return
        }
        walkDirection = zoomDirection
        // Keep excess time when a tick crosses the turn endpoint: anticipation
        // and travel share one timeline and cannot restart after a slow frame.
        val burstSeconds = interactionTimer - zoomTurnSeconds
        val jump = leap
        if (jump != null) {
            if (reducedMotionEnabled || !canPlay()) {
                stopOnGround()
                cancelZoomie()
                bridge.state = PetState.IDLE
                changeMode(Mode.ALERT, ACTION_PLANT_SECONDS)
                bridge.currentFrame = FRAME_ALERT
                return
            }
            if (jump.ready) {
                val params = bridge.stepPosition() ?: return
                leapTime = burstSeconds
                val phase = jump.clock.travel(leapTime)
                clearTransforms()
                bridge.currentFrame = FRAME_ALERT
                params.x = (zoomStartX + (zoomEndX - zoomStartX) * phase).toInt().coerceIn(0, maxWindowX())
                params.y = (groundY() - gaitSize * jump.clock.lift(leapTime)).toInt().coerceAtLeast(0)
                bridge.updateWindowLayout(params)
                if (leapTime >= jump.clock.duration) {
                    cancelZoomie()
                    bridge.state = PetState.IDLE
                    beginActionAfterPlant(Mode.SNIFF, 1.1f)
                }
                return
            }
            if (burstSeconds < .16f) return
            releaseLeap()
        }
        // Anticipate on planted feet, at the same camera as the standing pose.
        // The old frame 9 is a separately framed lying dog, not a run contact.
        if (burstSeconds < .16f) {
            stopOnGround()
            clearTransforms()
            bridge.currentFrame = FRAME_DRAG
            return
        }
        val params = bridge.stepPosition() ?: return
        val previousX = params.x
        // Plan the short burst within the available floor. This curve reaches
        // both endpoints at rest, including when a nearby edge shortens the run.
        val progress = com.pixelpals.app.core.motion.GroundGait.progress(burstSeconds - .16f, .74f)
        params.x = (zoomStartX + (zoomEndX - zoomStartX) * progress).toInt().coerceIn(0, maxWindowX())
        params.y = groundY()
        bridge.updateWindowLayout(params)
        gaitDistance += abs(params.x - previousX)

        bridge.currentFrame = if (zoomStartX == zoomEndX) FRAME_ALERT
            else CorgiGait.frameAt(gaitDistance, gaitSize, running = true)
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animOffsetY = 0f
        bridge.animRotation = 0f

        if (burstSeconds >= 0.9f) {
            isZooming = false
            zoomTurnSeconds = 0f
            bridge.state = PetState.IDLE
            beginActionAfterPlant(Mode.SNIFF, 1.1f)
        }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        bracing = false
        greetAfterWalk = null
        cancelTurn()
        cancelZoomie()
        pendingAction = null
        pendingActionDuration = 0f
        cancelPostureTransition()
        clearTransforms()
        bridge.currentFrame = FRAME_DRAG
        // PetView launches shared physics if a released gesture remains DRAGGING.
        // Taking ownership in midair used to snap Corgi directly to the floor.
        val airborne = (bridge.getWindowParams()?.y ?: groundY()) < groundY() - 1
        if (bridge.state == PetState.FALLING || bridge.state == PetState.JUMPING ||
            (bridge.state == PetState.DRAGGING && (airborne || abs(velocityY) > abs(velocityX)))) return

        super.onInteract()
        isZooming = true
        interactionTimer = 0f
        zoomStartDirection = walkDirection
        zoomDirection = if (velocityX >= 0f) 1f else -1f
        zoomTurnSeconds = if (hasTurnArtwork && zoomDirection != walkDirection) CorgiTurnMotion.DURATION_SECONDS else 0f
        if (zoomTurnSeconds == 0f) walkDirection = zoomDirection
        zoomStartX = (bridge.getWindowParams()?.x ?: 0).coerceIn(0, maxWindowX())
        zoomEndX = (zoomStartX + zoomDirection * bridge.petSpriteSize * .28f).toInt().coerceIn(0, maxWindowX())
        if (firefighterReverse != null && !reducedMotionEnabled && canPlay()) {
            val end = (zoomStartX + zoomDirection * gaitSize *
                com.pixelpals.app.core.motion.CorgiLeap(bridge.petStage).reach).toInt().coerceIn(0, maxWindowX())
            if (abs(end - zoomStartX) >= gaitSize * .45f) {
                zoomEndX = end
                leap = FirefighterLeap((bridge as android.view.View).context.assets, bridge.petStage, zoomDirection < 0f)
            }
        }
        currentSpeed = 0f
        gaitDistance = 0f
        walkTravel.reset()
        clearTransforms()
        bridge.currentFrame = FRAME_DRAG
        bridge.showBubble("💨🐾")
    }

    private fun releaseLeap() {
        leapTime = -1f
        leap?.close()
        leap = null
    }

    override fun destroy() {
        releaseLeap()
        super.destroy()
    }

    private fun cancelZoomie() {
        releaseLeap()
        if (!isZooming) return
        if (interactionTimer < zoomTurnSeconds) {
            walkDirection = zoomStartDirection * if (CorgiTurnMotion.poseAt(interactionTimer).mirrored) -1f else 1f
        }
        isZooming = false
        zoomTurnSeconds = 0f
        interactionTimer = 0f
        clearTransforms()
    }

    override fun updateDrag(dt: Float) {
        bracing = false
        greetAfterWalk = null
        super.updateDrag(dt)
        if (mode == Mode.LOOK || pendingAction != null) startWalk()
        cancelTurn()
        cancelZoomie()
        cancelPostureTransition()
        bridge.animScaleX = if (walkDirection >= 0f) 1f else -1f
        updateSuspension(dt, 1f)
    }

    internal fun updateSuspension(dt: Float, weight: Float) {
        val expressive: Boolean = !reducedMotionEnabled && canPlay() && hasTurnArtwork
        carry.advance(dt, if (expressive) weight else 0f)
        bridge.currentFrame = carry.frame
        bridge.animRotation = carry.tilt
        bridge.animOffsetY = -carry.lift * gaitSize
    }

    internal fun finishLanding() {
        reset()
        changeMode(Mode.ALERT, .42f)
        bridge.currentFrame = FRAME_ALERT
        landing = true
    }

    override fun updateFalling(dt: Float) {
        super.updateFalling(dt)
        clearTransforms()
    }

    override fun updateJumping(dt: Float) {
        super.updateJumping(dt)
        clearTransforms()
    }

    override fun reset() {
        bracing = false
        cancelZoomie()
        cancelTurn()
        cancelPostureTransition()
        pendingAction = null
        pendingActionDuration = 0f
        super.reset()
        startWalk()
    }

    fun resumeAfterFetch(facingLeft: Boolean): Unit = resumeAfterCare(facingLeft, false)

    fun resumeAfterCare(facingLeft: Boolean, wasResting: Boolean, completed: Boolean = false): Unit {
        pendingAction = null
        pendingActionDuration = 0f
        reset()
        walkDirection = if (facingLeft) -1f else 1f
        // Match the upright final care pose before beginning another stride.
        // Starting WALK immediately replaced it with a stretched running contact.
        if (wasResting && hasPostureArtwork) {
            postureTransition = null
            mode = Mode.REST
            modeTimer = 0f
            modeDuration = .65f
            clearTransforms()
            stopOnGround()
            bridge.currentFrame = CorgiPostureMotion.restingFrame(0f)
        } else {
            changeMode(if (wasResting) Mode.REST else Mode.ALERT, .65f)
            bridge.currentFrame = if (wasResting) FRAME_REST else FRAME_DRAG
            if (completed && !wasResting && hasTurnArtwork && canPlay() && !reducedMotionEnabled) {
                pendingAction = Mode.LOOK
                pendingActionDuration = CorgiExpression.LOOK.durationSeconds
            }
        }
        bridge.animScaleX = walkDirection
    }

    private fun approach(value: Float, target: Float, delta: Float): Float {
        return when {
            value < target -> (value + delta).coerceAtMost(target)
            value > target -> (value - delta).coerceAtLeast(target)
            else -> target
        }
    }

    private companion object {
        const val POSTURE_ATLAS_PATH = "pets/corgi/corgi_motion_v2.json"
        const val FRAME_DRAG = 0
        // Frame 1 has lifted paws: holding it at rest makes Corgi look lame.
        const val FRAME_ALERT = FRAME_DRAG
        const val FRAME_SNIFF = 3
        const val FRAME_DIG = 4
        const val FRAME_BONE = 5
        const val FRAME_REST = 6
        const val FRAME_REST_BLINK = 7
        const val FRAME_BELLY_RUB = 8
        const val ACTION_PLANT_SECONDS = .18f
    }
}
