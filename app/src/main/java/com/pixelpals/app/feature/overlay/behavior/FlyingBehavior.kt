package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.visuals.BloopSheet
import com.pixelpals.app.core.motion.PetArtworkScale
import android.graphics.Canvas
import com.pixelpals.app.core.domain.PetState
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.FlightGesture
import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.visuals.FlightGesturePainter

/** Pause the native flight without moving the window or advancing the suspended mode. */
abstract class FlyingBehavior(
    bridge: PetViewBridge,
    random: PetRandom,
    private val species: PetType,
) : BaseBehavior(bridge, random) {
    internal var gesture: FlightGesture? = null
        private set
    internal var flightCompleted: Boolean = false
        private set
    private var gentleNext: Boolean = false
    private var direction: Float = 1f
    private var entryScale: Float = 1f
    private var entryFrame: Int = 0
    private var entryLift: Float = 0f
    private var entryX: Float = 0f
    private var entryTilt: Float = 0f
    protected abstract fun canPauseFlight(): Boolean
    protected abstract fun updateFlight(dt: Float): Unit

    final override val instinctActive: Boolean get() = gesture != null
    final override val readyForInstinct: Boolean
        get() = !isLoading && !instinctActive && bridge.state == PetState.IDLE && canPauseFlight() &&
            (spriteSheetBitmap != null || frames.isNotEmpty() && frames.none { it == null })

    final override fun tryStartInstinct(chapter: InstinctChapter?, ritual: Boolean): Boolean =
        startFlight(afterPlay = false, chapter = chapter, ritual = ritual)

    internal fun startFlight(afterPlay: Boolean, chapter: InstinctChapter?, ritual: Boolean = false): Boolean {
        if (!readyForInstinct || ritual && chapter != null) return false
        if ((ritual || chapter != null) && bridge.petStatus.energy < FlightGesture.GENTLE_ENERGY) return false
        flightCompleted = false
        direction = if (bridge.animScaleX < 0f) -1f else 1f
        entryScale = bridge.animScaleY
        entryFrame = bridge.currentFrame
        entryX = bridge.animOffsetX
        entryLift = bridge.animOffsetY
        entryTilt = bridge.animRotation
        gesture = if (ritual) FlightGesture.ritual(species, bridge.petStage)
            else FlightGesture.spontaneous(species, bridge.petStage, bridge.petStatus.energy, gentleNext, afterPlay, chapter)
        return true
    }

    protected val flightScale = PetArtworkScale.growthScale(species, bridge.petStage)

    final override fun updateIdle(dt: Float): Unit {
        val action: FlightGesture = gesture ?: return updateFlight(dt)
        if (!canPauseFlight() || bridge.needsQuiet ||
            (action.ritual || action.chapter != null) && bridge.petStatus.energy < FlightGesture.GENTLE_ENERGY) {
            cancelInstinct()
            return updateFlight(dt)
        }
        if (!action.advance(dt)) {
            flightCompleted = true
            gentleNext = !action.gentle
            cancelInstinct()
            return
        }
        val size: Float = bridge.petSpriteSize * bridge.spriteScale * (if (BloopSheet.owns(spriteSheetSpec?.atlasPath)) 1f else spriteAtlasDrawScale)
        bridge.currentFrame = action.frame
        bridge.animOffsetX = entryX + direction * action.x * size
        bridge.animOffsetY = entryLift - action.lift * size
        bridge.animRotation = entryTilt + direction * action.tilt
        bridge.animScaleX = if (action.facesLeft) -direction else direction
        bridge.animScaleY = 1f
        bridge.animAlpha = action.alpha
    }

    final override fun drawAtlasOverlay(canvas: Canvas, halfSize: Float, frameIndex: Int): Unit {
        val action: FlightGesture = gesture ?: return
        val illusionist: Boolean = BloopSheet.owns(spriteSheetSpec?.atlasPath)
        val size: Float = halfSize * 2f / (if (illusionist) spriteAtlasDrawScale else 1f)
        FlightGesturePainter.draw(canvas, action, size, illusionist)
    }

    final override fun cancelInstinct(): Unit {
        if (gesture == null) return
        gesture = null
        bridge.currentFrame = entryFrame
        bridge.animScaleX = direction
        bridge.animScaleY = entryScale
        bridge.animOffsetX = entryX
        bridge.animOffsetY = entryLift
        bridge.animRotation = entryTilt
        bridge.animAlpha = 1f
    }

    override fun onInteract(): Unit {
        cancelInstinct()
        super.onInteract()
    }

    override fun reset(): Unit {
        cancelInstinct()
        super.reset()
    }
}
