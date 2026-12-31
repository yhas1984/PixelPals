package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.InstinctChapter
import android.view.View
import android.view.WindowManager
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.motion.MOKI_TONGUE_AIM
import com.pixelpals.app.core.motion.MokiMode
import com.pixelpals.app.core.motion.MokiHunt
import com.pixelpals.app.core.visuals.MokiInsect
import com.pixelpals.app.core.visuals.NinjaArt
import com.pixelpals.app.core.motion.MokiMotionController
import com.pixelpals.app.core.motion.MokiPose
import com.pixelpals.app.core.motion.PetRandom

class MokiBehavior(
    bridge: PetViewBridge,
    override val random: PetRandom,
) : BaseBehavior(bridge, random) {
    private var restRequested: Boolean = false
    private val restFade = com.pixelpals.app.core.rest.RestFadeTransition()
    override fun onScheduledRestRequested(requested: Boolean) {
        restRequested = requested
        controller.requestRest(requested)
        if (!requested) cancelRestFade()
    }
    private fun cancelRestFade() {
        if (!restFade.active) return
        restFade.cancel()
        (bridge as View).alpha = 1f
    }
    override fun advanceScheduledRestTransition(delta: Float, reducedMotion: Boolean) {
        if (!restRequested || !reducedMotion) {
            cancelRestFade()
            return
        }
        if (!restFade.active && canStartScheduledSleep(true)) return
        val params = bridge.getWindowParams() ?: return
        if (!restFade.active) restFade.start()
        val relocate: Boolean = restFade.advance(delta)
        (bridge as View).alpha = restFade.opacity
        if (relocate) {
            controller.updateViewport(bridge.screenWidth, bridge.screenHeight, bridge.petSpriteSize.toFloat(),
                bridge.topSystemInsetPx, bridge.bottomSystemInsetPx)
            pose = controller.settleAtBottom(params.x + bridge.petSpriteSize * .5f)
            syncPoseToBridge()
        }
    }
    override fun destroy() {
        cancelRestFade()
        super.destroy()
    }
    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean =
        !restFade.active && (controller.readyForRest || (reducedMotion && controller.surface == com.pixelpals.app.core.motion.MokiSurface.BOTTOM && controller.mode == MokiMode.CRAWL))

    // Care scenes are always upright, even when entered from a wall or the ceiling.
    private val cellSize: Float get() = bridge.petSpriteSize * bridge.spriteScale * spriteAtlasDrawScale
    override val careBaselineOffsetY: Float?
        get() = if (ninjaArt != null) cellSize * (NinjaArt.GROUND - .5f) else super.careBaselineOffsetY

    override val resourceIds: List<Int> = emptyList()
    override fun isFrameMirrored(index: Int): Boolean = ninjaArt == null && index == MOKI_TONGUE_AIM
    private val controller: MokiMotionController = MokiMotionController(
        density = (bridge as View).resources.displayMetrics.density,
        growth = PetArtworkScale.growthScale(PetType.MOKI, bridge.petStage),
    )
    private var pose: MokiPose = controller.getPose()
    internal val trailSurface get() = pose.surface
    internal val hidesExtras get() = pose.mode == MokiMode.CAMOUFLAGE
    internal val betweenSurfaces get() = reachingWall || pose.mode == MokiMode.CORNER
    private val insect = MokiInsect(bridge.petStage)
    private var hunt: MokiHunt? = null
    private var gripping: Boolean = false
    internal override val instinctActive: Boolean get() = hunt != null

    internal override val readyForInstinct: Boolean
        get() = !isLoading && controller.mode == MokiMode.PERCH && !restRequested && hunt == null

    internal override fun tryStartInstinct(chapter: InstinctChapter?, ritual: Boolean): Boolean {
        if (!readyForInstinct) return false
        hunt = MokiHunt(bridge.petStage, chapter, ritual)
        return true
    }

    internal override fun cancelInstinct() {
        if (hunt == null) return
        hunt = null
        bridge.currentFrame = pose.frameIndex
    }

    override fun drawAtlasOverlay(canvas: android.graphics.Canvas, halfSize: Float, frameIndex: Int) {
        val chase = hunt ?: return
        val side = 2f * halfSize
        // The aim cell alone is mirrored inside BaseBehavior. Keep the prey on the strike side.
        val sign = if (isFrameMirrored(frameIndex)) -1f else 1f
        canvas.save()
        canvas.scale(sign, 1f)
        // The right wall has no margin above the source cell. Approach above the
        // eye there instead of putting the insect beyond the top of the window.
        val ninja = ninjaArt
        if (ninja != null) {
            insect.draw(canvas, chase, (ninja.tip.x - .5f) * side,
                (ninja.tip.y - .5f) * side, side, (ninja.approach - .5f) * side)
        } else if (bridge.animRotation == -90f) {
            insect.draw(canvas, chase, side * .418f, -side * .19f, side, side * .418f)
        } else {
            insect.draw(canvas, chase, (insect.tipU - .5f) * side, (insect.tipV - .5f) * side,
                side, halfSize * 1.095f)
        }
        canvas.restore()
    }

    init {
        loadSpriteSheetAssetAsync("pets/moki/moki_sheet_v1.json")
    }

    override fun updateIdle(dt: Float) {
        if (isLoading || spriteSheetBitmap == null || spriteFrameRects.isEmpty()) return
        controller.updateViewport(
            bridge.screenWidth,
            bridge.screenHeight,
            bridge.petSpriteSize.toFloat(),
            topSystemInset = bridge.topSystemInsetPx,
            bottomSystemInset = bridge.bottomSystemInsetPx,
            cornerEntryPx = -(ninjaArt?.corners?.first()?.x ?: 0f) * cellSize,
            cornerExitPx = -(ninjaArt?.corners?.last()?.y ?: 0f) * cellSize,
        )
        hunt?.let {
            if (it.advance(dt)) {
                bridge.currentFrame = it.frame
                return
            }
            hunt = null
        }
        pose = controller.update(dt, allowCamouflage = ninjaArt != null && !restRequested &&
            !((bridge as? com.pixelpals.app.PetView)?.isMotionReduced ?: false) &&
            android.animation.ValueAnimator.areAnimatorsEnabled())
        syncPoseToBridge()
        bridge.state = when (pose.mode) {
            MokiMode.TONGUE, MokiMode.LANDING, MokiMode.FLING -> PetState.INTERACTING
            else -> PetState.IDLE
        }
    }

    override fun updateInteracting(dt: Float) {
        if (gripping) {
            bridge.currentFrame = 19
            return
        }
        updateIdle(dt)
    }

    private val reachingWall: Boolean
        get() = controller.mode == MokiMode.LANDING || controller.mode == MokiMode.FLING

    override fun onHold() {
        if (reachingWall) return
        cancelInstinct()
        gripping = true
        bridge.playHaptic(15)
    }

    override fun onHoldReleased() {
        if (!gripping) return
        gripping = false
        bridge.state = PetState.IDLE
    }

    override fun onInteract() {
        if (reachingWall) return
        gripping = false
        cancelInstinct()
        controller.startTongueStrike()
        bridge.state = PetState.INTERACTING
        bridge.trackInteraction()
        bridge.playHaptic(24)
        bridge.showBubble("👅")
    }

    override fun onRelease(velocityX: Float, velocityY: Float) {
        gripping = false
        syncControllerToWindow()
        controller.returnToEdge()
        bridge.state = PetState.INTERACTING
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        gripping = false
        syncControllerToWindow()
        controller.releaseDrag(velocityX, velocityY)
        bridge.state = PetState.INTERACTING
    }

    override fun updateDrag(dt: Float) {
        gripping = false
        syncControllerToWindow()
        bridge.currentFrame = 17
        bridge.animRotation = 0f
    }

    override fun updateFalling(dt: Float) {
        updateIdle(dt)
    }

    override fun updateJumping(dt: Float) {
        updateIdle(dt)
    }

    override fun reset() {
        gripping = false
        cancelInstinct()
        if (controller.mode == MokiMode.DRAGGING) {
            syncControllerToWindow()
            controller.returnToEdge()
        }
        super.reset()
    }

    private fun syncControllerToWindow() {
        val params: WindowManager.LayoutParams = bridge.getWindowParams() ?: return
        controller.updateViewport(
            bridge.screenWidth,
            bridge.screenHeight,
            bridge.petSpriteSize.toFloat(),
            topSystemInset = bridge.topSystemInsetPx,
            bottomSystemInset = bridge.bottomSystemInsetPx,
        )
        val halfViewSize: Float = bridge.petSpriteSize * 0.5f
        val centerX: Float = params.x + halfViewSize
        val centerY: Float = params.y + halfViewSize
        if (controller.mode != MokiMode.DRAGGING) {
            controller.startDrag(centerX, centerY)
        } else {
            controller.moveDrag(centerX, centerY)
        }
        pose = controller.getPose()
    }

    private fun syncPoseToBridge() {
        val params: WindowManager.LayoutParams = bridge.getWindowParams() ?: return
        bridge.currentFrame = pose.frameIndex
        bridge.animRotation = pose.rotationDegrees
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.animOffsetX = 0f
        bridge.animOffsetY = 0f
        // El controller trabaja con el CENTRO del sprite; el view (2x el sprite)
        // se traduce a coordenadas lógicas de la esquina del sprite en PetView.
        // Clamp contra el sprite (no contra el view 2x) para poder llegar a los
        // bordes reales de la pantalla en cualquier resolución.
        val halfSpriteSize: Int = (bridge.petSpriteSize * 0.5f).toInt()
        params.x = (pose.x - halfSpriteSize).toInt()
            .coerceIn(0, (bridge.screenWidth - bridge.petSpriteSize).coerceAtLeast(0))
        params.y = (pose.y - halfSpriteSize).toInt()
            .coerceIn(0, (bridge.screenHeight - bridge.petSpriteSize).coerceAtLeast(0))
        bridge.updateWindowLayout(params)
    }
}
