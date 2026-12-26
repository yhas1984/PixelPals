package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.motion.LumiMotionClip
import com.pixelpals.app.core.motion.BondMoment
import com.pixelpals.app.core.motion.LumiMotionController
import com.pixelpals.app.core.motion.LumiMotionSpec
import com.pixelpals.app.core.motion.LumiMode
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.visuals.LumiMagicPainter
import com.pixelpals.app.feature.home.CompanionRitual
import com.pixelpals.app.core.visuals.LumiOrb
import com.pixelpals.app.feature.home.RoutineStep
import com.pixelpals.app.feature.home.ContextPose
import com.pixelpals.app.status.PetMood
import kotlin.math.roundToInt

/** Production adapter for Lumi's JSON-driven motion controller. */
class LumiBehavior(
    bridge: PetViewBridge,
    override val random: PetRandom,
) : BaseBehavior(bridge, random) {
    private var scheduledRestRequested: Boolean = false
    private var reducedMotionEnabled: Boolean = false
    override fun onScheduledRestRequested(requested: Boolean) { scheduledRestRequested = requested }
    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean {
        reducedMotionEnabled = reducedMotion
        return configured && (controller.mode == LumiMode.IDLE ||
            controller.mode == LumiMode.SLEEP ||
            (reducedMotion && controller.mode == LumiMode.WALK))
    }

    override fun advanceScheduledRestTransition(delta: Float, reducedMotion: Boolean) {
        reducedMotionEnabled = reducedMotion
    }

    override val isSleeping: Boolean get() = controller.mode == LumiMode.SLEEP
    internal val isCasting: Boolean get() = controller.mode == LumiMode.MAGIC

    internal fun finishStory() {
        sparkStart = null
        magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
        if (controller.mode != LumiMode.MAGIC && controller.mode != LumiMode.SOCIAL) return
        controller.reset()
        syncPoseToBridge(controller.getPose())
        if (bridge.state == PetState.INTERACTING) bridge.state = PetState.IDLE
    }

    override val resourceIds: List<Int> = emptyList()

    private val controller = LumiMotionController(random, PetArtworkScale.growthScale(PetType.LUMI, bridge.petStage))
    private var configured = false
    private var grounded = false
    private var magicSeconds: Float = 0f
    private val orbPosition: PointF = PointF()
    private var sparkStart: Float? = null
    private var orbMirrored = false
    internal val orbOnLeft: Boolean get() = (orbPosition.x < .5f) xor facingLeft xor orbMirrored
    override fun isFrameMirrored(index: Int): Boolean = LumiOrb.mirrored(index)
    private var articulated: Boolean = false
    private var mealGlow: Boolean = false
    private var magicFlourishCooldown: Float = MAGIC_FIRST_DELAY_SECONDS

    init {
        loadSpriteSheetAssetAsync("pets/lumi/lumi_motion_v2.json") { spec ->
            controller.setSpec(
                LumiMotionSpec(
                    spec.clips.associate { clip ->
                        clip.id to LumiMotionClip(
                            id = clip.id,
                            frames = clip.frames,
                            loop = clip.loop,
                            frameDurationSeconds = clip.frameDurationMs / 1000f,
                            astralRest = astralArt != null && clip.id == "sleep",
                        )
                    }
                )
            )
            configured = true
            syncControllerToWindow()
        }
    }

    override fun updateIdle(dt: Float) {
        updateMotion(dt)
    }

    override fun updateInteracting(dt: Float) {
        updateMotion(dt)
    }

    override fun updateAutonomous(dt: Float) {
        updateMotion(dt)
    }

    override fun updateJumping(dt: Float) {
        updateMotion(dt)
    }

    override fun updateFalling(dt: Float) {
        // PetView owns shared fling physics. The controller is resynchronised
        // when that physics settles and calls reset().
        syncControllerToWindow()
    }

    override fun updateDrag(dt: Float) {
        syncControllerToWindow()
        bridge.currentFrame = 4
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
    }

    override val canInvite: Boolean get() = configured && controller.mode == LumiMode.IDLE && !scheduledRestRequested

    internal override fun onContextPose(pose: ContextPose): Unit {
        if (!canInvite || reducedMotionEnabled || bridge.needsQuiet) return
        when (pose) {
            ContextPose.SPARK -> {
                sparkStart = magicSeconds
                controller.holdIdle(1f)
            }
            ContextPose.GLOW -> {
                controller.holdIdle(2.5f)
                // A fading invitation should not be followed by another star a few seconds later.
                magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
            }
            ContextPose.MAGIC -> if (controller.startMagicFlourish()) magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
            else -> onBondMoment(BondMoment.PET)
        }
    }

    override fun onBondMoment(moment: BondMoment): Unit {
        if (controller.mode != LumiMode.IDLE || reducedMotionEnabled || bridge.needsQuiet || scheduledRestRequested) return
        if (moment.lumiClip == "magic") magicFlourishCooldown = 0f
        else if (controller.startSocialGreeting()) {
            mealGlow = moment == BondMoment.FEED
            magicFlourishCooldown = MAGIC_FIRST_DELAY_SECONDS
        }
    }

    override fun onInteract() {
        mealGlow = false
        val clipId = controller.startInteraction()
        bridge.state = PetState.INTERACTING
        bridge.trackInteraction()
        bridge.playHaptic(32)
        bridge.showBubble(if (clipId == "magic") "✨" else "💛")
    }

    override fun reset() {
        mealGlow = false
        syncControllerToWindow()
        controller.reset()
        // The tired cue needs 1.5 s of quiet. After landing, allow it before rolling a long walk.
        if (bridge.petStatus.energy in 29..49 && !bridge.needsQuiet && !scheduledRestRequested &&
            bridge.petStatus.mood != PetMood.SLEEPY) controller.holdIdle(2.2f)
        magicFlourishCooldown = MAGIC_FIRST_DELAY_SECONDS
        super.reset()
    }

    private fun updateMotion(dt: Float) {
        if (!configured || isLoading || spriteSheetBitmap == null || spriteFrameRects.isEmpty()) return

        syncControllerToWindow()
        magicSeconds += dt
        val shouldSleep: Boolean = scheduledRestRequested || bridge.petStatus.mood == PetMood.SLEEPY ||
            bridge.petStatus.energy <= 28 || bridge.needsQuiet
        if (shouldSleep || routine?.current != RoutineStep.WALK) controller.cancelVisit()
        if (!reducedMotionEnabled && !shouldSleep && controller.mode == LumiMode.IDLE) {
            when (nextRoutineStep()) {
                RoutineStep.WALK -> controller.visitSpot(requireNotNull(routine).destination)
                RoutineStep.INSPECT -> onBondMoment(BondMoment.FEED)
                RoutineStep.PLAY -> if (controller.startMagicFlourish()) magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
                RoutineStep.CONNECT -> onBondMoment(BondMoment.PET)
                RoutineStep.SETTLE -> {
                    controller.holdIdle(3.2f)
                    magicFlourishCooldown = MAGIC_FIRST_DELAY_SECONDS
                }
                null -> Unit
            }
        }
        val farewell = bridge.farewell != null
        if (farewell) magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
        var pose = controller.update(deltaSeconds = dt, shouldSleep = shouldSleep, waitForGame = bridge.waitingForGame || farewell)
        if (!reducedMotionEnabled && !shouldSleep) {
            if (controller.mode != LumiMode.MAGIC && magicFlourishCooldown > 0f && bridge.petStatus.energy >= 50) {
                magicFlourishCooldown = (magicFlourishCooldown - dt).coerceAtLeast(0f)
            }
            if (!farewell && !bridge.waitingForGame && routine?.blocksAmbient != true && controller.mode == LumiMode.IDLE &&
                magicFlourishCooldown <= 0f && controller.startMagicFlourish()) {
                magicFlourishCooldown = (if (bridge.petStage == PetStage.BABY) 8f else MAGIC_COOLDOWN_SECONDS) +
                    random.nextFloat() * 4f
                pose = controller.getPose()
            }
        }
        syncPoseToBridge(pose)
        if (pose.mode != LumiMode.SOCIAL) mealGlow = false
        bridge.state = when (pose.mode) {
            LumiMode.HOP_UP,
            LumiMode.HOP_DOWN,
            LumiMode.POUNCE,
            LumiMode.SOCIAL,
            LumiMode.MAGIC -> PetState.INTERACTING
            else -> PetState.IDLE
        }
    }

    override fun drawAtlasUnderlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {
        orbMirrored = isFrameMirrored(frameIndex)
        val art = astralArt
        val orb = if (art == null) LumiOrb.at(bridge.petStage, frameIndex) else art.orbs[frameIndex]
        if (orb == null) {
            articulated = false
            return
        }
        val body = bodyLanguage
        val signal = needPose
        articulated = !reducedMotionEnabled && !bridge.needsQuiet && !scheduledRestRequested &&
            ((controller.mode == LumiMode.IDLE && bridge.state == PetState.IDLE) ||
                (controller.mode == LumiMode.SOCIAL && bridge.state == PetState.INTERACTING)) &&
            body?.prepare(frameIndex, signal?.jointTime ?: controller.poseSeconds, bridge.petStatus.energy,
                bridge.petStatus.bond, signal?.gesture) == true
        if (articulated) requireNotNull(body).mapPoint(orb.u, orb.v, orbPosition)
        else orbPosition.set(orb.u, orb.v)
        LumiMagicPainter.drawAura(
            canvas, 0f, 0f, halfSize * 2f, magicSeconds + (needPose?.seconds ?: 0f), magicIntensity(),
            reducedMotionEnabled, orbPosition.x, orbPosition.y,
        )
    }

    override fun drawAtlasCell(canvas: Canvas, atlas: Bitmap, source: Rect, cell: RectF, index: Int) {
        if (articulated) requireNotNull(bodyLanguage).draw(canvas, cell, paint)
        else super.drawAtlasCell(canvas, atlas, source, cell, index)
    }

    override fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {
        if (astralArt != null && frameIndex == 14) return
        val carried: Boolean = bridge.state == PetState.DRAGGING || bridge.state == PetState.FALLING
        if (!carried && !reducedMotionEnabled && controller.mode == LumiMode.WALK && routine?.current == RoutineStep.WALK) {
            LumiMagicPainter.drawTrail(canvas, 0f, 0f, halfSize * 2f, false, magicSeconds)
        }
        LumiMagicPainter.drawMotes(
            canvas, 0f, 0f, halfSize * 2f, magicSeconds + (needPose?.seconds ?: 0f), magicIntensity(),
            reducedMotionEnabled, orbPosition.x, orbPosition.y, if (carried) 0f else controller.magicProgress,
        )
        if (!carried && !reducedMotionEnabled && !bridge.needsQuiet) bridge.farewell?.let {
            LumiMagicPainter.drawFarewell(canvas, (orbPosition.x - .5f) * halfSize * 2f,
                (orbPosition.y - .5f) * halfSize * 2f, halfSize * 2f, it)
        }
        sparkStart?.let { start ->
            val phase = magicSeconds - start
            if (phase >= 1f || !bridge.waitingForGame || carried || reducedMotionEnabled) sparkStart = null
            else LumiMagicPainter.drawMealGlow(canvas, (orbPosition.x - .5f) * halfSize * 2f,
                (orbPosition.y - .5f) * halfSize * 2f, halfSize * 2f, phase)
        }
        if (!carried && !reducedMotionEnabled && !bridge.needsQuiet && controller.mode == LumiMode.SOCIAL) {
            if (mealGlow) {
                LumiMagicPainter.drawMealGlow(canvas, (orbPosition.x - .5f) * halfSize * 2f,
                    (orbPosition.y - .5f) * halfSize * 2f, halfSize * 2f, controller.socialProgress)
            } else {
                LumiMagicPainter.drawAffection(canvas, halfSize * .58f, -halfSize * .42f, halfSize * 2f, controller.socialProgress)
            }
        }
    }

    private fun magicIntensity(): Float = LumiMagicPainter.intensity(when (controller.mode) {
        LumiMode.MAGIC -> 1f
        LumiMode.SLEEP -> .25f
        LumiMode.WAKE -> .45f
        LumiMode.IDLE, LumiMode.SOCIAL -> .75f
        else -> .65f
    }, bridge.petStatus.energy, bridge.petStatus.bond, bridge.needsQuiet || bridge.petStatus.mood == PetMood.SLEEPY) *
        (if (reducedMotionEnabled || bridge.needsQuiet) 1f else reactions?.glow ?: 1f) * (needPose?.light ?: 1f) *
        CompanionRitual.farewellLight(bridge.farewell)

    private companion object {
        const val MAGIC_FIRST_DELAY_SECONDS: Float = 4.5f
        const val MAGIC_COOLDOWN_SECONDS: Float = 11f
    }

    private fun syncControllerToWindow() {
        controller.updateViewport(
            width = bridge.screenWidth,
            height = bridge.screenHeight,
            drawSize = bridge.petSpriteSize.toFloat(),
            topSystemInset = bridge.topSystemInsetPx,
            bottomSystemInset = bridge.bottomSystemInsetPx,
        )
        val params = bridge.getWindowParams() ?: return
        if (configured && !grounded) {
            params.y = bridge.groundY
            bridge.updateWindowLayout(params)
            grounded = true
        }
        val halfSize = bridge.petSpriteSize * 0.5f
        controller.setPosition(params.x + halfSize, params.y + halfSize)
    }

    private fun syncPoseToBridge(pose: com.pixelpals.app.core.motion.LumiPose) {
        val params = bridge.getWindowParams() ?: return
        val halfSize = bridge.petSpriteSize * 0.5f
        params.x = (pose.x - halfSize).roundToInt()
            .coerceIn(0, (bridge.screenWidth - bridge.petSpriteSize).coerceAtLeast(0))
        params.y = (pose.y - halfSize).roundToInt()
            .coerceIn(bridge.topSystemInsetPx, (bridge.screenHeight - bridge.bottomSystemInsetPx - bridge.petSpriteSize).coerceAtLeast(bridge.topSystemInsetPx))
        bridge.updateWindowLayout(params)
        bridge.currentFrame = pose.frameIndex
        bridge.animScaleX = if (pose.facingRight) 1f else -1f
        bridge.animScaleY = 1f
        bridge.animRotation = 0f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
    }
}
