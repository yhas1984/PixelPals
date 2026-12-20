package com.pixelpals.app.feature.overlay.behavior

import android.graphics.Canvas
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.motion.LumiMotionClip
import com.pixelpals.app.core.motion.LumiMotionController
import com.pixelpals.app.core.motion.LumiMotionSpec
import com.pixelpals.app.core.motion.LumiMode
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.visuals.LumiMagicPainter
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

    override val resourceIds: List<Int> = emptyList()

    private val controller = LumiMotionController(random)
    private var configured = false
    private var grounded = false
    private var magicSeconds: Float = 0f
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

    override fun onInteract() {
        val clipId = controller.startInteraction()
        bridge.state = PetState.INTERACTING
        bridge.trackInteraction()
        bridge.playHaptic(32)
        bridge.showBubble(if (clipId == "magic") "✨" else "💛")
    }

    override fun reset() {
        syncControllerToWindow()
        controller.reset()
        magicFlourishCooldown = MAGIC_FIRST_DELAY_SECONDS
        super.reset()
    }

    private fun updateMotion(dt: Float) {
        if (!configured || isLoading || spriteSheetBitmap == null || spriteFrameRects.isEmpty()) return

        syncControllerToWindow()
        magicSeconds += dt
        var pose = controller.update(
            deltaSeconds = dt,
            shouldSleep = scheduledRestRequested || bridge.petStatus.mood == PetMood.SLEEPY || bridge.petStatus.energy <= 28,
        )
        if (!reducedMotionEnabled) {
            if (controller.mode != LumiMode.MAGIC && magicFlourishCooldown > 0f) {
                magicFlourishCooldown = (magicFlourishCooldown - dt).coerceAtLeast(0f)
            }
            if (controller.mode == LumiMode.IDLE && magicFlourishCooldown <= 0f && controller.startMagicFlourish()) {
                magicFlourishCooldown = MAGIC_COOLDOWN_SECONDS
                pose = controller.getPose()
            }
        }
        syncPoseToBridge(pose)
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
        val orbX: Float = if (controller.mode == LumiMode.WALK) .38f else .63f
        LumiMagicPainter.drawAura(
            canvas, 0f, 0f, halfSize * 2f, magicSeconds, magicIntensity(),
            reducedMotionEnabled, orbXFraction = orbX,
        )
    }

    override fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int) {
        val orbX: Float = if (controller.mode == LumiMode.WALK) .38f else .63f
        LumiMagicPainter.drawMotes(
            canvas, 0f, 0f, halfSize * 2f, magicSeconds, magicIntensity(),
            reducedMotionEnabled, orbXFraction = orbX,
        )
    }

    private fun magicIntensity(): Float = when (controller.mode) {
        LumiMode.MAGIC -> 1f
        LumiMode.SLEEP -> .25f
        LumiMode.WAKE -> .45f
        LumiMode.IDLE, LumiMode.SOCIAL -> .75f
        else -> .65f
    }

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
