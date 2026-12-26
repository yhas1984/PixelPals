package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.visuals.AtlasOutfit
import com.pixelpals.app.core.motion.SubpixelTravel
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.visuals.FlightFrames
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.roundToInt
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.visuals.PetStageVisuals
import android.view.View

/**
 * ImpBehavior — Diablillo Travieso.
 * IA: Vuelo (0-1, 2-3), Escalada vertical (4-5-6), Interacción (7-8-9).
 */
class ImpBehavior(bridge: PetViewBridge, override val random: PetRandom) : FlyingBehavior(bridge, random, PetType.DIABLILLO) {

    private var restRequested: Boolean = false
    private val restFade = com.pixelpals.app.core.rest.RestFadeTransition()
    override fun onScheduledRestRequested(requested: Boolean) {
        restRequested = requested
        if (!requested) cancelRestFade()
    }
    override fun canStartScheduledSleep(reducedMotion: Boolean): Boolean =
        !restFade.active && impState == ImpState.FLYING &&
            kotlin.math.hypot(velX, velY) <= 1f && abs(bridge.animRotation) <= .1f

    private fun cancelRestFade() {
        if (!restFade.active) return
        restFade.cancel()
        (bridge as? android.view.View)?.alpha = 1f
    }
    override fun advanceScheduledRestTransition(delta: Float, reducedMotion: Boolean) {
        if (!restRequested || !reducedMotion) {
            cancelRestFade()
            return
        }
        if (!restFade.active && canStartScheduledSleep(true)) return
        if (!restFade.active) restFade.start()
        val resetPose: Boolean = restFade.advance(delta)
        (bridge as? android.view.View)?.alpha = restFade.opacity
        if (resetPose) {
            impState = ImpState.FLYING
            velX = 0f
            velY = 0f
            bridge.animRotation = 0f
            bridge.animOffsetX = 0f
            bridge.animOffsetY = 0f
            bridge.animScaleY = 1f
            bridge.currentFrame = 0
        }
    }
    override fun destroy() {
        cancelRestFade()
        super.destroy()
    }

    override val resourceIds: List<Int> = FlightFrames.imp

    init {
        if (hasStageFrameAtlas()) loadSpriteSheetAssetAsync("pets/diablillo/diablillo_frames.json") else loadFramesAsync()
    }

    private fun hasStageFrameAtlas(): Boolean {
        val petType = bridge.petType ?: return false
        if (AtlasOutfit.PIRATE.selected(petType)) return true
        val context = (bridge as? View)?.context ?: return false
        val path = PetStageVisuals.stageAssetPath(petType, bridge.petStage, "pets/diablillo/diablillo_frames.json")
        return try {
            context.assets.open(path).use { true }
        } catch (_: Exception) {
            false
        }
    }

    private enum class ImpState { FLYING, CLIMBING, DASHING }
    private var impState = ImpState.FLYING
    private val travel = SubpixelTravel()
    private var climbed = 0f
    private var climbTimer = 0f
    private var climbDuration = 1.8f
    private var isClimbingRight = false 

    override fun getBaseSpeed(): Float = if (impState == ImpState.CLIMBING) 120f else 250f

    override fun canPauseFlight(): Boolean =
        !restRequested && impState == ImpState.FLYING && !restFade.active

    override fun updateFlight(dt: Float) {
        if (isLoading) return
        when (impState) {
            ImpState.FLYING -> updateFlying(dt)
            ImpState.CLIMBING -> updateClimbing(dt)
            ImpState.DASHING -> updateDashing(dt)
        }
    }

    private fun updateDashing(dt: Float) {
        time += dt
        val params = bridge.getWindowParams() ?: return
        val dashSpeed = 560f
        params.x = (params.x + travel.advance((if (isClimbingRight) dashSpeed else -dashSpeed) * dt))
            .coerceIn(0, safeMaxX())
        params.y = params.y.coerceIn(safeMinY(), safeMaxY())
        bridge.currentFrame = if ((time * 14f).toInt() % 2 == 0) 2 else 3
        bridge.animScaleX = if (isClimbingRight) 1f else -1f
        bridge.animOffsetX = if (isClimbingRight) 4f else -4f
        bridge.updateWindowLayout(params)
        if (time > 0.55f) {
            impState = ImpState.FLYING
            velX = if (isClimbingRight) -210f else 210f
            bridge.animOffsetX = 0f
        }
    }

    private fun updateFlying(dt: Float) {
        if (restRequested) {
            settleForRest(dt)
            return
        }
        updateDecision(dt)
        applyMovement(dt)
        time += dt

        if (abs(velX) > 40f) {
            bridge.currentFrame = if ((time * 5f).toInt() % 2 == 0) 2 else 3
            bridge.animScaleX = if (velX > 0) 1f else -1f
        } else {
            bridge.currentFrame = if ((time * 5f).toInt() % 2 == 0) 0 else 1
            bridge.animScaleX = 1f
        }
        bridge.animOffsetY = sin(time * 3f) * 10f * flightScale

        val params = bridge.getWindowParams() ?: return
        if (params.x <= 0 || params.x >= bridge.screenWidth - bridge.petSpriteSize) {
            startClimbing(params.x >= bridge.screenWidth - bridge.petSpriteSize)
        }
    }

    private fun settleForRest(dt: Float) {
        val step: Float = dt.coerceIn(0f, 1f / 30f)
        val factor: Float = kotlin.math.exp(-6f * step)
        velX *= factor
        velY *= factor
        val params = bridge.getWindowParams() ?: return
        params.x = (params.x + velX * step).roundToInt().coerceIn(0, safeMaxX())
        params.y = (params.y + velY * step).roundToInt().coerceIn(safeMinY(), safeMaxY())
        bridge.updateWindowLayout(params)
        time += step
        bridge.currentFrame = if ((time * 5f).toInt() % 2 == 0) 0 else 1
        bridge.animOffsetX *= factor
        bridge.animOffsetY *= factor
        bridge.animRotation *= factor
    }

    private fun startClimbing(isRight: Boolean) {
        impState = ImpState.CLIMBING
        climbTimer = 0f
        climbed = 0f
        travel.reset()
        climbDuration = 1.2f + random.nextFloat() * 1.6f
        isClimbingRight = isRight
        velX = 0f
        velY = -getBaseSpeed()
        bridge.animRotation = if (isRight) -90f else 90f
        bridge.animScaleX = if (isRight) 1f else -1f 
        bridge.showBubble("😈")
    }

    private fun updateClimbing(dt: Float) {
        climbTimer += dt
        time += dt
        val params = bridge.getWindowParams() ?: return
        val previous = params.y
        params.y = (previous + travel.advance(velY * dt)).coerceIn(safeMinY(), safeMaxY())
        climbed += kotlin.math.abs(params.y - previous)
        params.x = if (isClimbingRight) bridge.screenWidth - bridge.petSpriteSize else 0
        
        bridge.currentFrame = 4 + (climbed / (20f * flightScale)).toInt() % 3
        if (climbTimer > climbDuration || params.y == safeMinY()) {
            impState = ImpState.FLYING
            velX = if (isClimbingRight) -200f else 200f
            velY = if (params.y < bridge.screenHeight * 0.4f) 120f else -120f
            bridge.animRotation = 0f
            bridge.animOffsetX = 0f
            bridge.animOffsetY = 0f
        }
        bridge.updateWindowLayout(params)
    }

    override fun updateDrag(dt: Float) {
        // Bloqueo total de rotación y volteretas durante el arrastre
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
        bridge.animScaleY = 1f
        bridge.currentFrame = 0
        bridge.animOffsetX = sin(time * 50f) * 5f
    }

    override fun updateFalling(dt: Float) {
        // Sin volteretas al soltar
        bridge.state = PetState.IDLE
        reset()
    }

    override fun onInteract() {
        super.onInteract()
        impState = ImpState.FLYING
        bridge.animRotation = 0f
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        super.onInteract()
        bridge.state = PetState.IDLE
        isClimbingRight = velocityX >= 0f
        travel.reset()
        impState = ImpState.DASHING
        time = 0f
        bridge.showBubble("💨")
    }

    override fun updateInteracting(dt: Float) {
        interactionTimer += dt
        // Ataque: Inflar(7), Escupir(8), Humo(9)
        when {
            interactionTimer < 0.5f -> bridge.currentFrame = 7
            interactionTimer < 1.2f -> bridge.currentFrame = 8
            interactionTimer < 1.8f -> bridge.currentFrame = 9
            else -> { bridge.state = PetState.IDLE; reset() }
        }
    }

    override fun reset() {
        super.reset()
        impState = ImpState.FLYING
        bridge.animAlpha = 1f
        bridge.animOffsetX = 0f
        bridge.animRotation = 0f
        bridge.animScaleX = 1f
    }
}
