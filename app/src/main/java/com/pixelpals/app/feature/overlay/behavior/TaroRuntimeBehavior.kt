package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.motion.InstinctChapter
import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.motion.TaroPinwheel
import com.pixelpals.app.core.runtime.pets.TaroRuntimeBrain
import com.pixelpals.app.core.runtime.pets.TaroRuntimeDefinition
import com.pixelpals.app.core.runtime.pets.TaroRuntimeState
import com.pixelpals.app.core.runtime.pets.TaroRuntimeMode
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.feature.care.CarePropPainter
import com.pixelpals.app.core.visuals.GardenerArt
import com.pixelpals.app.feature.home.HomeScenePainter

/** Production behavior for Taro's approved quadruped Runtime V2. */
class TaroRuntimeBehavior(
    bridge: PetViewBridge,
    random: PetRandom,
    private val taro: TaroRuntimeBrain = TaroRuntimeBrain(random),
) : RuntimePetBehavior<TaroRuntimeState>(
    bridge = bridge,
    random = random,
    definition = TaroRuntimeDefinition.value,
    brain = taro,
    simulationSpeedMultiplier = TaroRuntimeDefinition.MOTION_SPEED_MULTIPLIER,
) {
    private val garden by lazy { HomeScenePainter() }
    private val wheel by lazy { CarePropPainter() }
    private var visitChapter: InstinctChapter? = null
    private var ritualVisit: Boolean = false
    internal override val instinctActive: Boolean
        get() = taro.visitDistance != null || runtimeSnapshot()?.brainState?.pinwheelOrigin != null

    private val visitDistance: Float
        get() = minOf(bridge.petSpriteSize * bridge.spriteScale * .85f, bridge.bounds.width * .42f)
    internal override val readyForInstinct: Boolean
        get() = runtimeSnapshot()?.brainState?.mode == TaroRuntimeMode.IDLE && taro.visitDistance == null &&
            visitDistance >= 24f

    internal override fun tryStartInstinct(chapter: InstinctChapter?, ritual: Boolean): Boolean {
        if (!readyForInstinct) return false
        visitChapter = chapter
        ritualVisit = ritual
        taro.visitDistance = visitDistance
        return true
    }

    internal override fun cancelInstinct() {
        taro.visitDistance = null
        if (runtimeSnapshot()?.brainState?.pinwheelOrigin != null) reset()
    }

    override fun drawAtlasOverlay(canvas: android.graphics.Canvas, halfSize: Float, frameIndex: Int) {
        val state = runtimeSnapshot()?.brainState ?: return
        if (state.pinwheelOrigin == null || state.mode != TaroRuntimeMode.CURIOSITY) return
        val rotation: Float = TaroPinwheel.angle(
            state.elapsedSeconds / TaroRuntimeDefinition.MOTION_SPEED_MULTIPLIER, visitChapter,
            if (ritualVisit) bridge.petStage else null)
        // Origin is the cell centre. Keep the whole rotor inside the touch window.
        if (gardenerArt != null) {
            val floor: Float = halfSize * (2f * GardenerArt.FLOOR / GardenerArt.SIDE - 1f)
            garden.drawStandingPinwheel(canvas, halfSize * 1.09f, -halfSize * .12f, floor, halfSize * .46f, rotation)
        } else {
            wheel.toyRotation = rotation
            wheel.draw(canvas, CareSceneAction.PLAY, halfSize * .99f, halfSize * .68f, halfSize * .52f,
                pet = PetType.TARO)
        }
    }
}
