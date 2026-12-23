package com.pixelpals.app.feature.overlay.behavior

import com.pixelpals.app.core.motion.PetRandom
import com.pixelpals.app.core.runtime.pets.YukiRuntimeBrain
import com.pixelpals.app.core.runtime.pets.YukiRuntimeDefinition
import com.pixelpals.app.core.runtime.pets.YukiRuntimeState

/** Production Runtime V2 behavior for Yuki. */
class YukiRuntimeBehavior(
    bridge: PetViewBridge,
    random: PetRandom,
) : RuntimePetBehavior<YukiRuntimeState>(
    bridge = bridge,
    random = random,
    definition = YukiRuntimeDefinition.value,
    brain = YukiRuntimeBrain(random),
) {
    override val frameGround: Float get() = pauseRoutine?.gesture?.ground ?: super.frameGround
    override fun getFrameCameraScale(index: Int): Float =
        pauseRoutine?.gesture?.takeIf { it.frame == index }?.cameraScale ?: 1f

    internal override val readyForInstinct: Boolean
        get() = !isLoading && spriteSheetBitmap != null && coolAndIdle
}
